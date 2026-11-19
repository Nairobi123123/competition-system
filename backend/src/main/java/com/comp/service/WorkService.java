package com.comp.service;

import static com.comp.common.WorkflowCatalog.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.*;
import com.comp.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WorkService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "zip", "rar", "7z", "pdf", "doc", "docx", "ppt", "pptx", "xls", "xlsx", "png", "jpg", "jpeg"
    );

    private final CompWorkMapper workMapper;
    private final CompWorkVersionMapper workVersionMapper;
    private final CompTeamMapper teamMapper;
    private final CompEditionMapper editionMapper;
    private final CompReviewTaskMapper reviewTaskMapper;
    private final WorkflowService workflowService;
    private final TeamAccessService teamAccessService;
    private final RuleVersionService ruleVersionService;

    @Value("${upload.dir}")
    private String uploadDir;

    @Transactional
    public Result<CompWork> upload(MultipartFile file, Long teamId, String workTitle) throws IOException {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以提交作品");
        CompTeam team = teamMapper.selectByIdForUpdate(teamId);
        if (team == null) return Result.fail("队伍不存在");
        if (!Objects.equals(team.getLeaderId(), UserContext.userId())) return Result.fail("仅队长可以提交作品");

        if (RECOMMENDED.equals(team.getStatus())) {
            return Result.fail("作品已完成评审和校级推荐，不能再修改");
        }
        if (!APPROVED.equals(team.getStatus())) {
            return Result.fail("报名尚未通过审核，请先完成报名修改和审批");
        }

        long activeReviewCount = reviewTaskMapper.selectCount(new LambdaQueryWrapper<CompReviewTask>()
                .eq(CompReviewTask::getTeamId, teamId)
                .in(CompReviewTask::getStatus, PENDING, COMPLETED));
        if (activeReviewCount > 0 && !REJECTED.equals(team.getStatus())) {
            return Result.fail("作品已进入评审，不能继续修改");
        }

        RuleVersionService.RuleSnapshot rule = ruleVersionService.teamRule(
                team.getEditionId(), team.getRuleVersionId());
        if (rule.workEnd() != null && LocalDateTime.now().isAfter(rule.workEnd())) {
            return Result.fail("作品提交已截止");
        }
        if (file.isEmpty()) return Result.fail("请选择作品文件");

        String original = file.getOriginalFilename() == null ? "作品文件" :
                Paths.get(file.getOriginalFilename()).getFileName().toString();
        String extension = extensionOf(original);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            return Result.fail("文件格式不支持，请上传压缩包、文档、演示文稿或图片");
        }
        Path directory = Paths.get(uploadDir, "works").toAbsolutePath().normalize();
        Files.createDirectories(directory);
        String storedName = UUID.randomUUID() + "." + extension;
        file.transferTo(directory.resolve(storedName).toFile());

        CompWork work = workMapper.selectOne(
                new LambdaQueryWrapper<CompWork>().eq(CompWork::getTeamId, teamId));
        if (work == null) work = new CompWork();
        int versionNo = work.getVersion() == null ? 1 : work.getVersion() + 1;
        LocalDateTime submittedAt = LocalDateTime.now();
        String normalizedTitle = workTitle == null || workTitle.isBlank() ? "未命名作品" : workTitle.trim();

        List<CompWorkVersion> currentVersions = workVersionMapper.selectList(
                new LambdaQueryWrapper<CompWorkVersion>()
                        .eq(CompWorkVersion::getTeamId, teamId)
                        .eq(CompWorkVersion::getStatus, CURRENT));
        for (CompWorkVersion currentVersion : currentVersions) {
            currentVersion.setStatus(HISTORY);
            workVersionMapper.updateById(currentVersion);
        }

        CompWorkVersion version = new CompWorkVersion();
        version.setTeamId(teamId);
        version.setVersionNo(versionNo);
        version.setWorkTitle(normalizedTitle);
        version.setFileName(original);
        version.setFilePath("works/" + storedName);
        version.setSubmittedBy(UserContext.userId());
        version.setSubmittedAt(submittedAt);
        version.setStatus(CURRENT);
        workVersionMapper.insert(version);

        work.setTeamId(teamId);
        work.setWorkTitle(normalizedTitle);
        work.setFileName(original);
        work.setFilePath("works/" + storedName);
        work.setSubmitTime(submittedAt);
        work.setVersion(versionNo);
        if (work.getId() == null) workMapper.insert(work);
        else workMapper.updateById(work);

        // 只发通知给老师，不再自动分配专家！
        if (team.getTeacherId() != null) {
            workflowService.notify(team.getTeacherId(), "学生已提交作品",
                    "队伍“" + team.getTeamName() + "”提交了作品", "REVIEW", teamId);
        }
        workflowService.notifyRole("SCHOOL_ADMIN", null, "作品待分配评审",
                "队伍“" + team.getTeamName() + "”已提交作品，请分配评审专家",
                "REVIEW", teamId);
        workflowService.record("提交作品", "WORK", work.getId(), "队长提交作品：" + work.getWorkTitle());
        return Result.ok(work);
    }
    public Result<CompWork> get(Long teamId) {
        if (!canView(teamId)) return Result.fail(403, "无权查看该作品");
        return Result.ok(workMapper.selectOne(
                new LambdaQueryWrapper<CompWork>().eq(CompWork::getTeamId, teamId)));
    }

    public Result<List<CompWorkVersion>> versions(Long teamId) {
        if (!canView(teamId)) return Result.fail(403, "无权查看该作品版本");
        List<CompWorkVersion> versions = workVersionMapper.selectList(
                new LambdaQueryWrapper<CompWorkVersion>()
                        .eq(CompWorkVersion::getTeamId, teamId)
                        .ne(CompWorkVersion::getStatus, VOIDED)
                        .orderByDesc(CompWorkVersion::getVersionNo));
        if (UserContext.is("EXPERT")) {
            versions = versions.stream()
                    .filter(version -> CURRENT.equals(version.getStatus()))
                    .toList();
        }
        return Result.ok(versions);
    }

    public DownloadFile download(Long teamId) throws IOException {
        CompTeam team = teamMapper.selectById(teamId);
        CompWorkVersion current = workVersionMapper.selectOne(new LambdaQueryWrapper<CompWorkVersion>()
                .eq(CompWorkVersion::getTeamId, teamId)
                .eq(CompWorkVersion::getStatus, CURRENT)
                .orderByDesc(CompWorkVersion::getVersionNo)
                .last("limit 1"));
        CompWork work = workMapper.selectOne(
                new LambdaQueryWrapper<CompWork>().eq(CompWork::getTeamId, teamId));
        if (team == null) return null;
        if (!teamAccessService.canAccessWork(team)) return null;
        if (current != null) return downloadFile(current.getFilePath(), current.getFileName());
        if (work == null || work.getFilePath() == null) return null;
        return downloadFile(work.getFilePath(), work.getFileName());
    }

    public DownloadFile downloadVersion(Long versionId) throws IOException {
        CompWorkVersion version = workVersionMapper.selectById(versionId);
        if (!canViewVersion(version)) return null;
        return downloadFile(version.getFilePath(), version.getFileName());
    }

    public boolean canViewVersion(CompWorkVersion version) {
        if (version == null) return false;
        CompTeam team = teamMapper.selectById(version.getTeamId());
        if (!teamAccessService.canAccessWork(team)) return false;
        return !UserContext.is("EXPERT") || CURRENT.equals(version.getStatus());
    }

    private DownloadFile downloadFile(String filePath, String fileName) throws IOException {
        if (filePath == null) return null;
        Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path file = base.resolve(filePath).normalize();
        if (!file.startsWith(base) || !Files.exists(file)) return null;
        String mediaType = Files.probeContentType(file);
        return new DownloadFile(new UrlResource(file.toUri()), fileName, mediaType);
    }

    public boolean canView(Long teamId) {
        return teamAccessService.canAccessWork(teamId);
    }

    private String extensionOf(String filename) {
        int index = filename.lastIndexOf('.');
        return index < 0 ? "" : filename.substring(index + 1).toLowerCase(Locale.ROOT);
    }

    public record DownloadFile(Resource resource, String fileName, String contentType) {}
}
