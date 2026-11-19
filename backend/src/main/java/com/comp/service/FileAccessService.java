package com.comp.service;

import static com.comp.common.WorkflowCatalog.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.UserContext;
import com.comp.entity.CompAward;
import com.comp.entity.CompCreditApp;
import com.comp.entity.CompFundApp;
import com.comp.entity.CompTeam;
import com.comp.entity.CompUser;
import com.comp.entity.CompWork;
import com.comp.entity.CompWorkVersion;
import com.comp.entity.Competition;
import com.comp.mapper.CompAwardMapper;
import com.comp.mapper.CompCreditAppMapper;
import com.comp.mapper.CompFundAppMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompUserMapper;
import com.comp.mapper.CompWorkMapper;
import com.comp.mapper.CompWorkVersionMapper;
import com.comp.mapper.CompetitionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class FileAccessService {

    private static final String PUBLIC_PREFIX = "/uploads/";

    private final CompWorkMapper workMapper;
    private final CompWorkVersionMapper workVersionMapper;
    private final CompAwardMapper awardMapper;
    private final CompFundAppMapper fundMapper;
    private final CompCreditAppMapper creditMapper;
    private final CompTeamMapper teamMapper;
    private final CompUserMapper userMapper;
    private final CompetitionMapper competitionMapper;
    private final TeamAccessService teamAccessService;

    @Value("${upload.dir}")
    private String uploadDir;

    public FileInfo load(String requestPath) throws IOException {
        if (requestPath == null || !requestPath.startsWith(PUBLIC_PREFIX)) return null;

        String relative = requestPath.substring(PUBLIC_PREFIX.length()).replace('\\', '/');
        Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path file = base.resolve(relative).normalize();
        if (!file.startsWith(base) || !Files.isRegularFile(file)) return null;
        if (!canAccess(requestPath, relative)) return null;

        String contentType = Files.probeContentType(file);
        return new FileInfo(new UrlResource(file.toUri()), file.getFileName().toString(), contentType);
    }

    private boolean canAccess(String requestPath, String relative) {
        CompWork work = workMapper.selectOne(new LambdaQueryWrapper<CompWork>()
                .eq(CompWork::getFilePath, relative)
                .last("limit 1"));
        if (work != null) return teamAccessService.canAccessWork(work.getTeamId());

        CompWorkVersion version = workVersionMapper.selectOne(new LambdaQueryWrapper<CompWorkVersion>()
                .eq(CompWorkVersion::getFilePath, relative)
                .last("limit 1"));
        if (version != null) {
            CompTeam team = teamMapper.selectById(version.getTeamId());
            if (!teamAccessService.canAccessWork(team)) return false;
            return !UserContext.is("EXPERT") || CURRENT.equals(version.getStatus());
        }

        CompAward award = awardMapper.selectOne(new LambdaQueryWrapper<CompAward>()
                .eq(CompAward::getCertificatePath, requestPath)
                .last("limit 1"));
        if (award != null) return teamAccessService.canView(award.getTeamId());

        CompFundApp fund = fundMapper.selectOne(new LambdaQueryWrapper<CompFundApp>()
                .eq(CompFundApp::getInvoicePath, requestPath)
                .last("limit 1"));
        if (fund != null) {
            CompTeam team = teamMapper.selectById(fund.getTeamId());
            return teamAccessService.canAccessFund(fund, team);
        }

        CompCreditApp credit = creditMapper.selectOne(new LambdaQueryWrapper<CompCreditApp>()
                .eq(CompCreditApp::getCertificatePath, requestPath)
                .last("limit 1"));
        if (credit == null) {
            credit = creditMapper.selectOne(new LambdaQueryWrapper<CompCreditApp>()
                    .like(CompCreditApp::getAuditNote, requestPath)
                    .last("limit 1"));
        }
        if (credit != null) return canAccessExternalCredit(credit);

        Competition competition = competitionMapper.selectOne(new LambdaQueryWrapper<Competition>()
                .eq(Competition::getAttachmentPath, requestPath)
                .last("limit 1"));
        if (competition != null) {
            return UserContext.is("SCHOOL_ADMIN") || PUBLISHED.equals(competition.getStatus());
        }
        return false;
    }

    private boolean canAccessExternalCredit(CompCreditApp credit) {
        Long userId = UserContext.userId();
        if (userId == null) return false;
        if (UserContext.is("SCHOOL_ADMIN") || Objects.equals(credit.getUserId(), userId)) return true;
        if (!UserContext.is("COLLEGE_ADMIN")) return false;

        CompUser applicant = userMapper.selectById(credit.getUserId());
        CompUser admin = userMapper.selectById(userId);
        return applicant != null && admin != null && admin.getCollegeId() != null
                && Objects.equals(applicant.getCollegeId(), admin.getCollegeId());
    }

    public record FileInfo(Resource resource, String fileName, String contentType) {
    }
}
