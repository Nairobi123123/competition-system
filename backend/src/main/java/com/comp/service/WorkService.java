package com.comp.service;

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
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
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
    private final CompTeamMapper teamMapper;
    private final CompTeamMemberMapper memberMapper;
    private final CompEditionMapper editionMapper;
    private final CompReviewTaskMapper reviewTaskMapper;
    private final CompUserMapper userMapper;
    private final WorkflowService workflowService;

    @Value("${upload.dir}")
    private String uploadDir;

    public Result<CompWork> upload(MultipartFile file, Long teamId, String workTitle) throws IOException {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以提交作品");
        CompTeam team = teamMapper.selectById(teamId);
        if (team == null) return Result.fail("队伍不存在");
        if (!Objects.equals(team.getLeaderId(), UserContext.userId())) return Result.fail("仅队长可以提交作品");

        // 🔥 修改点 1：放开 REJECTED（被驳回）状态的限制，允许重新提交
        if (!Set.of("APPROVED", "RECOMMENDED", "REJECTED").contains(team.getStatus())) {
            return Result.fail("您的报名未通过审核，或者还在审核中，暂无法提交作品");
        }

        long reviewCount = reviewTaskMapper.selectCount(new LambdaQueryWrapper<CompReviewTask>()
                .eq(CompReviewTask::getTeamId, teamId));
        // 注意：如果是被驳回重交，可能之前已经建了评审任务，这里要防冲突（或者你在打回时就把旧评审任务删了）
        if (reviewCount > 0 && !"REJECTED".equals(team.getStatus())) {
            return Result.fail("作品已进入评审，不能继续修改");
        }

        CompEdition edition = editionMapper.selectById(team.getEditionId());
        if (edition != null && edition.getWorkEnd() != null && LocalDateTime.now().isAfter(edition.getWorkEnd())) {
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
        work.setTeamId(teamId);
        work.setWorkTitle(workTitle == null || workTitle.isBlank() ? "未命名作品" : workTitle.trim());
        work.setFileName(original);
        work.setFilePath("works/" + storedName);
        work.setSubmitTime(LocalDateTime.now());
        work.setVersion(work.getVersion() == null ? 1 : work.getVersion() + 1);
        if (work.getId() == null) workMapper.insert(work);
        else workMapper.updateById(work);

        // 如果是被打回重新提交的，状态改回待学院审核
        if ("REJECTED".equals(team.getStatus())) {
            team.setStatus("PENDING_COLLEGE");
            teamMapper.updateById(team);
        }

        // 只发通知给老师，不再自动分配专家！
        if (team.getTeacherId() != null) {
            workflowService.notify(team.getTeacherId(), "学生已提交作品",
                    "队伍“" + team.getTeamName() + "”提交了作品", "REVIEW", teamId);
        }
        workflowService.record("提交作品", "WORK", work.getId(), "队长提交作品：" + work.getWorkTitle());
        return Result.ok(work);
    }
    public Result<CompWork> get(Long teamId) {
        return Result.ok(workMapper.selectOne(
                new LambdaQueryWrapper<CompWork>().eq(CompWork::getTeamId, teamId)));
    }

    public DownloadFile download(Long teamId) throws IOException {
        CompTeam team = teamMapper.selectById(teamId);
        CompWork work = workMapper.selectOne(
                new LambdaQueryWrapper<CompWork>().eq(CompWork::getTeamId, teamId));
        if (team == null || work == null || work.getFilePath() == null) return null;
        if (!canView(team)) return null;
        Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path file = base.resolve(work.getFilePath()).normalize();
        if (!file.startsWith(base) || !Files.exists(file)) return null;
        String mediaType = Files.probeContentType(file);
        return new DownloadFile(new UrlResource(file.toUri()), work.getFileName(), mediaType);
    }

    public boolean canView(Long teamId) {
        CompTeam team = teamMapper.selectById(teamId);
        return team != null && canView(team);
    }

    private boolean canView(CompTeam team) {
        Long userId = UserContext.userId();
        if (UserContext.is("SCHOOL_ADMIN", "COLLEGE_ADMIN")) return true;
        if (UserContext.is("STUDENT")) {
            return memberMapper.selectCount(new LambdaQueryWrapper<CompTeamMember>()
                    .eq(CompTeamMember::getTeamId, team.getId())
                    .eq(CompTeamMember::getUserId, userId)) > 0;
        }
        if (UserContext.is("TEACHER")) return Objects.equals(team.getTeacherId(), userId);
        if (UserContext.is("EXPERT")) {
            return reviewTaskMapper.selectCount(new LambdaQueryWrapper<CompReviewTask>()
                    .eq(CompReviewTask::getTeamId, team.getId())
                    .eq(CompReviewTask::getExpertId, userId)) > 0;
        }
        return false;
    }

    private String extensionOf(String filename) {
        int index = filename.lastIndexOf('.');
        return index < 0 ? "" : filename.substring(index + 1).toLowerCase(Locale.ROOT);
    }

    public record DownloadFile(Resource resource, String fileName, String contentType) {}
}
