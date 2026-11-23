package com.comp.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_INTEGRATION_TESTS", matches = "true")
class MySQLCoreFlowIntegrationTest {

    private static final String DATABASE = "competition_system_it_" + UUID.randomUUID().toString().replace("-", "");
    private static final String DB_HOST = System.getenv().getOrDefault("TEST_DB_HOST", "localhost");
    private static final String DB_PORT = System.getenv().getOrDefault("TEST_DB_PORT", "3306");
    private static final String ADMIN_URL = System.getenv().getOrDefault(
            "TEST_DB_ADMIN_URL",
            "jdbc:mysql://" + DB_HOST + ":" + DB_PORT + "/?useUnicode=true&characterEncoding=utf8"
                    + "&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false"
                    + "&allowMultiQueries=true"
    );
    private static final String DB_USER = System.getenv().getOrDefault("TEST_DB_USER", "root");
    private static final String DB_PASSWORD = System.getenv().getOrDefault("TEST_DB_PASSWORD", "123456");
    private static Path uploadDir;

    @Autowired
    private TestRestTemplate restTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @DynamicPropertySource
    static void configureTestDatabase(DynamicPropertyRegistry registry) throws Exception {
        initializeDatabase();
        registry.add("spring.datasource.url", MySQLCoreFlowIntegrationTest::databaseUrl);
        registry.add("spring.datasource.username", () -> DB_USER);
        registry.add("spring.datasource.password", () -> DB_PASSWORD);
        registry.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        registry.add("upload.dir", () -> uploadDir.toString());
        registry.add("jwt.secret", () -> "integration-test-secret-key-at-least-32-characters");
    }

    @AfterAll
    static void cleanup() throws Exception {
        try (Connection connection = DriverManager.getConnection(ADMIN_URL, DB_USER, DB_PASSWORD);
             Statement statement = connection.createStatement()) {
            statement.execute("DROP DATABASE IF EXISTS `" + DATABASE + "`");
        }
        if (uploadDir != null && Files.exists(uploadDir)) {
            try (var paths = Files.walk(uploadDir)) {
                paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (Exception ignored) {
                        // Test cleanup should not hide the actual test failure.
                    }
                });
            }
        }
    }

    @Test
    void completeRoleFlowFromRegistrationToCreditsAndFunds() throws Exception {
        String student1 = login("2023001");
        String student2 = login("2023002");
        String student3 = login("2023003");
        String student4 = login("2023004");
        String teacher = login("t001");
        String college = login("c001");
        String school = login("s001");
        String expert = login("e001");
        String expert2 = login("e002");
        String sysAdmin = login("admin");
        assertSuccess(getJson("/api/team/college-quota", college));

        JsonNode forbiddenDelete = exchangeJson(
                HttpMethod.DELETE, "/api/competition/99999", student1, null);
        assertEquals(403, forbiddenDelete.path("code").asInt());

        JsonNode studentSearch = getJson(
                "/api/team/search-student?keyword=2023002", student1);
        assertSuccess(studentSearch);
        assertFalse(studentSearch.path("data").get(0).has("phone"));
        assertFalse(studentSearch.path("data").get(0).has("email"));

        JsonNode profile = getJson("/api/profile", student1);
        assertSuccess(profile);
        assertEquals("2023001", profile.path("data").path("username").asText());
        assertSuccess(putJson("/api/profile", student1, Map.of(
                "phone", "13800000000",
                "email", "student@example.com"
        )));
        JsonNode updatedProfile = getJson("/api/profile", student1);
        assertEquals("13800000000", updatedProfile.path("data").path("phone").asText());
        JsonNode invalidProfile = putJson("/api/profile", student1, Map.of(
                "phone", "123",
                "email", "invalid"
        ));
        assertEquals(400, invalidProfile.path("code").asInt());

        JsonNode created = postJson("/api/team", student1, Map.of(
                "editionId", 2,
                "teamName", "端到端集成测试队",
                "teacherId", 10,
                "memberIds", List.of(2)
        ));
        assertSuccess(created);
        long teamId = created.path("data").path("team").path("id").asLong();
        assertEquals("PENDING_MEMBER", created.path("data").path("team").path("status").asText());
        assertFalse(containsWorkTeam(getJson("/api/teacher/works", teacher), teamId));

        JsonNode teacherBefore = getJson("/api/team/pending-teacher", teacher);
        assertNoTeam(teacherBefore.path("data"), teamId);

        JsonNode invitations = getJson("/api/team/invitations", student2);
        assertTrue(containsTeam(invitations.path("data"), teamId));
        assertSuccess(postJson("/api/team/" + teamId + "/invitation", student2,
                Map.of("accept", true)));

        JsonNode teacherAfter = getJson("/api/team/pending-teacher", teacher);
        assertTrue(containsTeam(teacherAfter.path("data"), teamId));
        assertFalse(containsWorkTeam(getJson("/api/teacher/works", teacher), teamId));
        assertSuccess(postJson("/api/team/" + teamId + "/confirm-teacher", teacher,
                Map.of("agree", "false", "reason", "请修改题目")));
        assertSuccess(putJson("/api/team/" + teamId, student1, Map.of(
                "teamName", "端到端集成测试队-重提",
                "teacherId", 10,
                "memberIds", List.of(2)
        )));
        JsonNode resubmitted = getJson("/api/team/" + teamId, student1);
        assertEquals("PENDING_TEACHER", resubmitted.path("data").path("team").path("status").asText());
        assertEquals("ACCEPTED", memberStatus(resubmitted.path("data").path("members"), 2));
        assertSuccess(postJson("/api/team/" + teamId + "/confirm-teacher", teacher,
                Map.of("agree", "true")));
        assertTrue(containsWorkTeam(getJson("/api/teacher/works", teacher), teamId));
        assertTrue(containsMessage(
                getJson("/api/message/my/page?page=1&size=50", college).path("data").path("records"),
                "报名待学院审核"));
        assertSuccess(postJson("/api/team/" + teamId + "/audit-college", college,
                Map.of("pass", "true", "reason", "学院通过")));
        JsonNode recommendBeforeWork = postJson("/api/team/" + teamId + "/recommend", school,
                Map.of("ok", "true"));
        assertEquals(400, recommendBeforeWork.path("code").asInt());
        assertTrue(recommendBeforeWork.path("msg").asText().contains("作品尚未提交"));

        Map<String, Object> editionUpdate = new HashMap<>();
        editionUpdate.put("id", 2);
        editionUpdate.put("competitionId", 2);
        editionUpdate.put("year", "2026");
        editionUpdate.put("editionName", "2026年中国大学生计算机设计大赛");
        editionUpdate.put("status", "REGISTERING");
        editionUpdate.put("isTeam", 1);
        editionUpdate.put("minTeamSize", 2);
        editionUpdate.put("maxTeamSize", 3);
        editionUpdate.put("reviewExpertCount", 1);
        editionUpdate.put("workEnd", "2020-01-01 00:00:00");
        assertSuccess(postJson("/api/competition/edition", school, editionUpdate));

        JsonNode duplicateRegistration = postJson("/api/team", student2, Map.of(
                "editionId", 2,
                "teamName", "重复报名",
                "teacherId", 10,
                "memberIds", List.of()
        ));
        assertEquals(400, duplicateRegistration.path("code").asInt());

        assertSuccess(uploadWork("/api/work/upload?teamId=" + teamId + "&workTitle=v1",
                student1, "work-v1.pdf", new byte[]{1, 2, 3}));
        assertSuccess(uploadWork("/api/work/upload?teamId=" + teamId + "&workTitle=v2",
                student1, "work-v2.pdf", new byte[]{4, 5, 6}));
        JsonNode statsAfterWork = getJson("/api/stats/school", school);
        assertTrue(statsAfterWork.path("data").path("pendingReviewAssignment").asInt() >= 1);
        assertTrue(containsMessage(
                getJson("/api/message/my/page?page=1&size=50", school).path("data").path("records"),
                "作品待分配评审"));

        JsonNode versions = getJson("/api/work/" + teamId + "/versions", student1);
        assertEquals(2, versions.path("data").size());
        long currentVersionId = 0;
        long historyVersionId = 0;
        for (JsonNode version : versions.path("data")) {
            if ("CURRENT".equals(version.path("status").asText())) currentVersionId = version.path("id").asLong();
            if ("HISTORY".equals(version.path("status").asText())) historyVersionId = version.path("id").asLong();
        }
        assertTrue(currentVersionId > 0);
        assertTrue(historyVersionId > 0);

        assertSuccess(postJson("/api/review/assign", school,
                Map.of("teamId", teamId, "expertId", 40)));
        JsonNode unassignedAfterRuleChange = getJson("/api/review/unassigned", school);
        JsonNode assignedTeam = findTeam(unassignedAfterRuleChange.path("data"), teamId);
        assertEquals(2, assignedTeam.path("requiredCount").asInt());
        assertSuccess(postJson("/api/review/assign", school,
                Map.of("teamId", teamId, "expertId", 41)));
        JsonNode assignmentHistory = getJson("/api/review/assignments", school);
        List<JsonNode> teamAssignments = findAssignments(assignmentHistory.path("data"), teamId);
        assertEquals(2, teamAssignments.size());
        assertTrue(teamAssignments.get(0).path("assignedBy").asLong() > 0);
        assertFalse(teamAssignments.get(0).path("assignedByName").asText().isBlank());
        assertFalse(teamAssignments.get(0).path("expertName").asText().isBlank());
        assertEquals(400, postJson("/api/review/assign", school,
                Map.of("teamId", teamId, "expertId", 40)).path("code").asInt());
        JsonNode expertVersions = getJson("/api/work/" + teamId + "/versions", expert);
        assertEquals(1, expertVersions.path("data").size());
        assertEquals("CURRENT", expertVersions.path("data").get(0).path("status").asText());
        assertEquals(HttpStatus.FORBIDDEN,
                exchangeBytes("/api/work/version/" + historyVersionId + "/download", expert).getStatusCode());
        assertEquals(HttpStatus.OK,
                exchangeBytes("/api/work/version/" + historyVersionId + "/download", student1).getStatusCode());

        JsonNode tasks = getJson("/api/review/my", expert);
        long reviewTaskId = findTaskId(tasks.path("data"), teamId);
        assertSuccess(postJson("/api/review/" + reviewTaskId + "/submit", expert,
                Map.of("score", 90, "comment", "集成测试评分一")));
        JsonNode partialStudentTeams = getJson("/api/team/my", student1);
        JsonNode partialTeam = findMyTeam(partialStudentTeams.path("data"), teamId);
        assertFalse(partialTeam.path("reviewCompleted").asBoolean());
        assertEquals("PENDING", partialTeam.path("reviewStatus").asText());
        assertEquals(1, partialTeam.path("completedReviewCount").asInt());
        assertEquals(2, partialTeam.path("requiredReviewCount").asInt());
        JsonNode recommendBeforeAllReviews = postJson("/api/team/" + teamId + "/recommend", school,
                Map.of("ok", "true"));
        assertEquals(400, recommendBeforeAllReviews.path("code").asInt());
        assertTrue(recommendBeforeAllReviews.path("msg").asText().contains("评审尚未完成"));

        JsonNode awardBeforeAllReviews = postJson("/api/award", school, Map.of(
                "teamId", teamId,
                "awardLevel", "国家级一等奖",
                "awardRank", "一等奖",
                "certificatePath", "/uploads/certificates/integration-award.pdf"
        ));
        assertEquals(400, awardBeforeAllReviews.path("code").asInt());

        JsonNode tasks2 = getJson("/api/review/my", expert2);
        long reviewTaskId2 = findTaskId(tasks2.path("data"), teamId);
        assertSuccess(postJson("/api/review/" + reviewTaskId2 + "/submit", expert2,
                Map.of("score", 96, "comment", "集成测试评分二")));
        JsonNode completedStudentTeams = getJson("/api/team/my", student1);
        JsonNode completedTeam = findMyTeam(completedStudentTeams.path("data"), teamId);
        assertTrue(completedTeam.path("reviewCompleted").asBoolean());
        assertEquals("COMPLETED", completedTeam.path("reviewStatus").asText());
        assertEquals(93.0, completedTeam.path("reviewScore").asDouble(), 0.001);
        JsonNode statsAfterReviews = getJson("/api/stats/school", school);
        assertTrue(statsAfterReviews.path("data").path("pendingSchool").asInt() >= 1);
        assertTrue(containsMessage(
                getJson("/api/message/my/page?page=1&size=50", school).path("data").path("records"),
                "评审完成待校级推荐"));
        List<JsonNode> completedAssignments = findAssignments(
                getJson("/api/review/assignments", school).path("data"), teamId);
        assertEquals(2, completedAssignments.size());
        assertTrue(completedAssignments.get(0).path("score").decimalValue().signum() > 0
                || completedAssignments.get(1).path("score").decimalValue().signum() > 0);
        assertSuccess(postJson("/api/team/" + teamId + "/recommend", school,
                Map.of("ok", "true")));
        JsonNode scoreboard = getJson("/api/award/scoreboard", school);
        JsonNode teamScore = findTeam(scoreboard.path("data"), teamId);
        assertEquals(2, teamScore.path("completedCount").asInt());
        assertEquals(2, teamScore.path("requiredCount").asInt());
        assertEquals(93.0, teamScore.path("score").asDouble(), 0.001);

        JsonNode expertDetail = getJson("/api/team/" + teamId, expert);
        assertSuccess(expertDetail);
        assertEquals(90.0,
                expertDetail.path("data").path("review").path("score").asDouble(), 0.001);

        JsonNode awardCertificate = uploadWork(
                "/api/award/certificate",
                school,
                "integration-award.pdf",
                "%PDF-1.4".getBytes(StandardCharsets.UTF_8)
        );
        assertSuccess(awardCertificate);
        String awardCertificatePath = awardCertificate.path("data").path("path").asText();
        JsonNode award = postJson("/api/award", school, Map.of(
                "teamId", teamId,
                "awardLevel", "国家级一等奖",
                "awardRank", "一等奖",
                "certificatePath", awardCertificatePath
        ));
        assertSuccess(award);
        long awardId = award.path("data").path("id").asLong();
        assertTrue(containsMessage(
                getJson("/api/message/my/page?page=1&size=50", student1).path("data").path("records"),
                "获奖信息已登记"));
        assertTrue(containsMessage(
                getJson("/api/message/my/page?page=1&size=50", student2).path("data").path("records"),
                "获奖信息已登记"));
        assertTrue(containsMessage(
                getJson("/api/message/my/page?page=1&size=50", college).path("data").path("records"),
                "获奖信息待学院核验"));
        assertSuccess(postJson("/api/award/" + awardId + "/audit-college", college,
                Map.of("pass", "true", "note", "学院核验")));
        assertTrue(containsMessage(
                getJson("/api/message/my/page?page=1&size=50", student1).path("data").path("records"),
                "获奖认定通过"));
        assertTrue(containsMessage(
                getJson("/api/message/my/page?page=1&size=50", student2).path("data").path("records"),
                "获奖认定通过"));

        JsonNode myAwards = getJson("/api/student/my-awards", student1);
        JsonNode approvedAward = findAward(myAwards.path("data"), awardId);
        assertEquals("APPROVED", approvedAward.path("status").asText());
        assertEquals(awardCertificatePath, approvedAward.path("certificatePath").asText());
        assertEquals(HttpStatus.OK,
                exchangeBytes("/api/file?path=" + awardCertificatePath, student1).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN,
                exchangeBytes("/api/file?path=" + awardCertificatePath, student3).getStatusCode());

        JsonNode credit = postJson("/api/credit/apply", student1, Map.of("awardId", awardId));
        assertSuccess(credit);
        long creditId = credit.path("data").path("id").asLong();
        assertTrue(containsMessage(
                getJson("/api/message/my/page?page=1&size=50", college).path("data").path("records"),
                "学分申请待学院审核"));
        assertSuccess(postJson("/api/credit/" + creditId + "/audit-college", college,
                Map.of("pass", "true", "note", "学院通过")));
        assertSuccess(postJson("/api/credit/" + creditId + "/audit-school", school,
                Map.of("pass", "true", "note", "学校通过")));
        assertEquals(400, postJson("/api/credit/apply", student1,
                Map.of("awardId", awardId)).path("code").asInt());

        JsonNode externalCertificate = uploadWork("/api/award/certificate", student1,
                "external-certificate.pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));
        assertSuccess(externalCertificate);
        JsonNode externalCredit = postJson("/api/credit/apply", student1, Map.of(
                "compName", "全国大学生英语竞赛",
                "awardLevel", "省级一等奖",
                "certificatePath", externalCertificate.path("data").path("path").asText(),
                "certDate", "2026-10-01"
        ));
        assertSuccess(externalCredit);
        long externalCreditId = externalCredit.path("data").path("id").asLong();
        assertSuccess(postJson("/api/credit/" + externalCreditId + "/audit-college", college,
                Map.of("pass", "true", "note", "校外证书核验")));
        assertSuccess(postJson("/api/credit/" + externalCreditId + "/audit-school", school,
                Map.of("pass", "true", "note", "校外学分终审")));
        JsonNode myCredits = getJson("/api/credit/my", student1);
        JsonNode externalRecord = findCredit(myCredits.path("data"), externalCreditId);
        assertEquals("全国大学生英语竞赛",
                externalRecord.path("externalCompetition").asText());
        assertEquals("省级一等奖",
                externalRecord.path("externalAwardLevel").asText());

        JsonNode invoiceUpload = uploadWork("/api/award/certificate", student1,
                "invoice.pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));
        assertSuccess(invoiceUpload);
        String invoicePath = invoiceUpload.path("data").path("path").asText();
        assertFalse(invoicePath.isBlank());
        JsonNode fund = postJson("/api/fund/apply", student1, Map.of(
                "teamId", teamId,
                "fundType", "交通费",
                "amount", 100,
                "description", "首次申请",
                "invoicePath", invoicePath
        ));
        assertSuccess(fund);
        JsonNode teacherStatsWithFund = getJson("/api/teacher/stats", teacher);
        assertTrue(teacherStatsWithFund.path("data").path("pendingFund").asInt() >= 1);
        JsonNode funds = getJson("/api/fund/my", student1);
        long fundId = funds.path("data").get(0).path("id").asLong();
        assertSuccess(postJson("/api/fund/" + fundId + "/audit-teacher", teacher,
                Map.of("pass", "false", "note", "补充材料")));
        assertSuccess(postJson("/api/fund/apply", student1, Map.of(
                "teamId", teamId,
                "fundType", "交通费",
                "amount", 120,
                "description", "补充后重新申请",
                "invoicePath", invoicePath
        )));
        JsonNode fundsAfterRetry = getJson("/api/fund/my", student1);
        assertEquals(1, fundsAfterRetry.path("data").size());
        assertEquals(fundId, fundsAfterRetry.path("data").get(0).path("id").asLong());
        assertEquals("PENDING_TEACHER", fundsAfterRetry.path("data").get(0).path("status").asText());
        assertSuccess(postJson("/api/fund/" + fundId + "/audit-teacher", teacher,
                Map.of("pass", "true", "note", "教师通过")));
        assertTrue(containsMessage(
                getJson("/api/message/my/page?page=1&size=50", college).path("data").path("records"),
                "经费申请待学院审核"));
        assertSuccess(postJson("/api/fund/" + fundId + "/audit-college", college,
                Map.of("pass", "true", "note", "学院通过")));
        assertSuccess(postJson("/api/fund/" + fundId + "/audit-school", school,
                Map.of("pass", "true", "note", "学校通过")));
        assertSuccess(postJson("/api/fund/" + fundId + "/bank-info", student1,
                Map.of("bankName", "中国工商银行", "bankAccount", "6222020202020202")));
        assertTrue(containsMessage(
                getJson("/api/message/my/page?page=1&size=50", school).path("data").path("records"),
                "经费打款账户待处理"));
        assertSuccess(postJson("/api/fund/" + fundId + "/mark-paid", school,
                Map.of("paymentNote", "集成测试模拟支付")));
        JsonNode paidFunds = getJson("/api/fund/my", student1);
        assertEquals("PAID", paidFunds.path("data").get(0).path("status").asText());
        assertFalse(paidFunds.path("data").get(0).path("paidAt").asText().isBlank());

        JsonNode secondTeamCreated = postJson("/api/team", student3, Map.of(
                "editionId", 2,
                "teamName", "资格名额测试队",
                "teacherId", 10,
                "memberIds", List.of()
        ));
        assertSuccess(secondTeamCreated);
        long secondTeamId = secondTeamCreated.path("data").path("team").path("id").asLong();
        JsonNode crossCollegeRejected = postJson("/api/team/" + secondTeamId + "/add-member",
                student3, Map.of("userId", 4));
        assertEquals(400, crossCollegeRejected.path("code").asInt());
        assertEquals("该届次不允许跨学院组队", crossCollegeRejected.path("msg").asText());

        assertSuccess(postJson("/api/competition/edition/2/rules", school, Map.of(
                "crossCollegeAllowed", true,
                "maxCompetitionsPerStudent", 0,
                "eligibleCollegeIds", List.of(1, 2),
                "eligibleMajors", List.of("软件工程"),
                "eligibleGrades", List.of("2023"),
                "quotas", Map.of("1", 1, "2", 5)
        )));
        assertSuccess(putJson("/api/team/" + secondTeamId, student3, Map.of(
                "teamName", "资格名额测试队-切换新规则",
                "teacherId", 10,
                "memberIds", List.of()
        )));
        JsonNode majorRejected = postJson("/api/team/" + secondTeamId + "/add-member",
                student3, Map.of("userId", 4));
        assertEquals(400, majorRejected.path("code").asInt());
        assertTrue(majorRejected.path("msg").asText().contains("专业不符合"));

        assertSuccess(postJson("/api/competition/edition/2/rules", school, Map.of(
                "crossCollegeAllowed", true,
                "maxCompetitionsPerStudent", 0,
                "eligibleCollegeIds", List.of(1, 2),
                "eligibleMajors", List.of("软件工程", "计算机科学与技术"),
                "eligibleGrades", List.of("2023"),
                "quotas", Map.of("1", 1, "2", 5)
        )));
        assertSuccess(putJson("/api/team/" + secondTeamId, student3, Map.of(
                "teamName", "资格名额测试队-最终规则",
                "teacherId", 10,
                "memberIds", List.of()
        )));
        assertSuccess(postJson("/api/team/" + secondTeamId + "/add-member",
                student3, Map.of("userId", 4)));
        assertSuccess(postJson("/api/team/" + secondTeamId + "/invitation",
                student4, Map.of("accept", true)));
        assertSuccess(postJson("/api/team/" + secondTeamId + "/confirm-teacher",
                teacher, Map.of("agree", "true")));
        JsonNode quotaRejected = postJson("/api/team/" + secondTeamId + "/audit-college",
                college, Map.of("pass", "true", "reason", "学院通过"));
        assertEquals(400, quotaRejected.path("code").asInt());
        assertTrue(quotaRejected.path("msg").asText().contains("名额已用完"));

        JsonNode quotas = getJson("/api/team/college-quota", college);
        JsonNode quotaRow = findTeamByEdition(quotas.path("data"), 2);
        assertEquals(1, quotaRow.path("used").asInt());
        assertEquals(1, quotaRow.path("quota").asInt());
        assertEquals(0, quotaRow.path("remaining").asInt());

        JsonNode downstreamReject = postJson("/api/team/" + teamId + "/recommend", school,
                Map.of("ok", "false", "reason", "释放测试名额"));
        assertEquals(400, downstreamReject.path("code").asInt());
        assertTrue(downstreamReject.path("msg").asText().contains("已产生作品"));
        executeSql("UPDATE comp_team SET status = 'REJECTED' WHERE id = " + teamId);
        assertSuccess(postJson("/api/team/" + secondTeamId + "/audit-college", college,
                Map.of("pass", "true", "reason", "使用释放名额")));

        JsonNode quotaReductionRejected = postJson("/api/competition/edition/2/rules", school, Map.of(
                "crossCollegeAllowed", true,
                "maxCompetitionsPerStudent", 0,
                "eligibleCollegeIds", List.of(1, 2),
                "eligibleMajors", List.of("软件工程", "计算机科学与技术"),
                "eligibleGrades", List.of("2023"),
                "quotas", Map.of("1", 0, "2", 5)
        ));
        assertEquals(400, quotaReductionRejected.path("code").asInt());
        assertTrue(quotaReductionRejected.path("msg").asText().contains("不能低于"));

        assertSuccess(postJson("/api/competition/edition/2/rules", school, Map.of(
                "crossCollegeAllowed", true,
                "maxCompetitionsPerStudent", 0,
                "eligibleCollegeIds", List.of(1, 2),
                "eligibleMajors", List.of("软件工程", "计算机科学与技术"),
                "eligibleGrades", List.of("2023"),
                "quotas", Map.of("1", 2, "2", 5)
        )));
        long concurrentTeamA = insertPendingCollegeTeam("并发名额A", 1L, 1L);
        long concurrentTeamB = insertPendingCollegeTeam("并发名额B", 3L, 1L);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<JsonNode>> calls = List.of(
                    () -> postJson("/api/team/" + concurrentTeamA + "/audit-college", college,
                            Map.of("pass", "true", "reason", "并发通过A")),
                    () -> postJson("/api/team/" + concurrentTeamB + "/audit-college", college,
                            Map.of("pass", "true", "reason", "并发通过B"))
            );
            List<Future<JsonNode>> futures = executor.invokeAll(calls);
            int successCount = 0;
            int rejectedCount = 0;
            for (Future<JsonNode> future : futures) {
                int code = future.get().path("code").asInt();
                if (code == 200) successCount++;
                if (code == 400) rejectedCount++;
            }
            assertEquals(1, successCount);
            assertEquals(1, rejectedCount);
        } finally {
            executor.shutdownNow();
        }

        JsonNode targetedNotice = postJson("/api/notice", school, Map.of(
                "title", "计算机学院定向通知",
                "content", "仅计算机与信息工程学院学生可见",
                "editionId", 2,
                "targetCollegeIds", List.of(2),
                "targetMajors", List.of("计算机科学与技术"),
                "targetGrades", List.of("2023")
        ));
        assertSuccess(targetedNotice);
        JsonNode student1Notices = getJson("/api/notice/list", student1);
        JsonNode student4Notices = getJson("/api/notice/list", student4);
        assertFalse(containsNotice(student1Notices.path("data"), "计算机学院定向通知"));
        assertTrue(containsNotice(student4Notices.path("data"), "计算机学院定向通知"));

        executeSql("UPDATE comp_edition SET register_end = DATE_ADD(CURRENT_DATE, INTERVAL 1 DAY) WHERE id = 2");
        JsonNode firstReminderRun = postJson("/api/reminder/run", school, Map.of());
        assertSuccess(firstReminderRun);
        assertTrue(firstReminderRun.path("data").path("registrationDeadline").asInt() > 0);
        JsonNode secondReminderRun = postJson("/api/reminder/run", school, Map.of());
        assertSuccess(secondReminderRun);
        assertEquals(0, secondReminderRun.path("data").path("registrationDeadline").asInt());

        assertSuccess(postJson("/api/competition/edition/2/rules", school, Map.of(
                "crossCollegeAllowed", true,
                "maxCompetitionsPerStudent", 1,
                "eligibleCollegeIds", List.of(1, 2),
                "eligibleMajors", List.of("软件工程", "计算机科学与技术"),
                "eligibleGrades", List.of("2023"),
                "quotas", Map.of("1", 2, "2", 5)
        )));
        JsonNode competitionLimitRejected = postJson("/api/team", student3, Map.of(
                "editionId", 2,
                "teamName", "超参赛上限测试队",
                "teacherId", 10,
                "memberIds", List.of()
        ));
        assertEquals(400, competitionLimitRejected.path("code").asInt());
        assertTrue(competitionLimitRejected.path("msg").asText().contains("同时参赛数量上限"));
        assertTrue(countSql("SELECT COUNT(*) FROM comp_edition_rule_version WHERE edition_id = 2") >= 3);
        assertTrue(countSql("SELECT COUNT(*) FROM comp_team WHERE edition_id = 2 AND rule_version_id IS NOT NULL") >= 2);

        JsonNode users = getJson("/api/sys/users", sysAdmin);
        assertSuccess(users);
        assertFalse(users.path("data").get(0).has("password"));

        ResponseEntity<byte[]> registrationExport = exchangeBytes(
                "/api/export/registrations?editionId=2", school);
        assertEquals(HttpStatus.OK, registrationExport.getStatusCode());
        byte[] csv = registrationExport.getBody();
        assertNotNull(csv);
        assertTrue(csv.length > 3);
        assertEquals((byte) 0xEF, csv[0]);
        assertEquals((byte) 0xBB, csv[1]);
        assertEquals((byte) 0xBF, csv[2]);
        String csvText = new String(csv, StandardCharsets.UTF_8);
        assertTrue(csvText.contains("竞赛,届次,队伍,状态"));

        assertEquals(HttpStatus.BAD_REQUEST, exchangeBytes(
                "/api/export/registrations?collegeId=2", college).getStatusCode());

        JsonNode logsPage = getJson("/api/sys/logs/page?page=1&size=5", sysAdmin);
        assertSuccess(logsPage);
        assertEquals(1, logsPage.path("data").path("page").asInt());
        assertTrue(logsPage.path("data").path("records").size() <= 5);

        JsonNode messagePage = getJson("/api/message/my/page?page=1&size=5", student1);
        assertSuccess(messagePage);
        assertTrue(messagePage.path("data").path("records").size() <= 5);

        assertSuccess(postJson("/api/auth/change-password", student1, Map.of(
                "oldPassword", "1234",
                "newPassword", "Integration@123"
        )));
        JsonNode invalidatedSession = getJson("/api/auth/me", student1);
        assertEquals(401, invalidatedSession.path("code").asInt());
        JsonNode relogin = postJson("/api/auth/login", null, Map.of(
                "username", "2023001",
                "password", "Integration@123"
        ));
        assertSuccess(relogin);
    }

    @Test
    void systemAdminConfiguresOrganizationAndImportsStudents() throws Exception {
        String sysAdmin = login("admin");
        assertSuccess(putJson("/api/sys/school", sysAdmin, Map.of("name", "跨校测试大学")));
        JsonNode school = getJson("/api/sys/school", sysAdmin);
        assertEquals("跨校测试大学", school.path("data").path("name").asText());
        ResponseEntity<byte[]> excelTemplate = exchangeBytes(
                "/api/sys/import/students/template?format=xlsx", sysAdmin);
        assertEquals(HttpStatus.OK, excelTemplate.getStatusCode());
        assertNotNull(excelTemplate.getBody());
        assertTrue(excelTemplate.getBody().length > 4);
        assertEquals((byte) 'P', excelTemplate.getBody()[0]);
        assertEquals((byte) 'K', excelTemplate.getBody()[1]);

        JsonNode collegeResult = postJson("/api/sys/college", sysAdmin, Map.of(
                "name", "跨校测试学院",
                "shortName", "测试学院",
                "dean", "测试院长",
                "enabled", true
        ));
        assertSuccess(collegeResult);
        long collegeId = collegeResult.path("data").path("id").asLong();

        JsonNode majorResult = postJson("/api/sys/major", sysAdmin, Map.of(
                "collegeId", collegeId,
                "name", "跨校测试专业",
                "enabled", true
        ));
        assertSuccess(majorResult);
        long majorId = majorResult.path("data").path("id").asLong();

        String csv = "\uFEFF" + String.join(",", List.of(
                "学号", "姓名", "学院", "专业", "年级", "班级", "手机号", "邮箱")) + "\r\n"
                + "IT2026001,导入学生甲,跨校测试学院,跨校测试专业,2026,测试2601,13800000001,a@example.com\r\n"
                + "IT2026002,导入学生乙,跨校测试学院,不存在专业,2026,测试2601,13800000002,b@example.com\r\n";
        byte[] csvBytes = csv.getBytes(StandardCharsets.UTF_8);
        JsonNode preview = uploadImport(
                "/api/sys/import/students/preview", sysAdmin, csvBytes, null);
        assertSuccess(preview);
        assertEquals(2, preview.path("data").path("totalRows").asInt());
        assertEquals(1, preview.path("data").path("validRows").asInt());
        assertEquals(1, preview.path("data").path("invalidRows").asInt());

        JsonNode imported = uploadImport(
                "/api/sys/import/students", sysAdmin, csvBytes, "Import@123");
        assertSuccess(imported);
        assertEquals(1, imported.path("data").path("created").asInt());
        assertEquals(1, imported.path("data").path("skipped").asInt());

        JsonNode importedLogin = postJson("/api/auth/login", null, Map.of(
                "username", "IT2026001",
                "password", "Import@123"
        ));
        assertSuccess(importedLogin);
        assertTrue(importedLogin.path("data").path("user").path("mustChangePassword").asBoolean());
        String importedToken = importedLogin.path("data").path("token").asText();
        JsonNode blocked = getJson("/api/student/stats", importedToken);
        assertEquals(403, blocked.path("code").asInt());

        assertSuccess(postJson("/api/auth/change-password", importedToken, Map.of(
                "oldPassword", "Import@123",
                "newPassword", "Imported@123"
        )));
        JsonNode oldSession = getJson("/api/auth/me", importedToken);
        assertEquals(401, oldSession.path("code").asInt());
        JsonNode changedPasswordLogin = postJson("/api/auth/login", null, Map.of(
                "username", "IT2026001",
                "password", "Imported@123"
        ));
        assertSuccess(changedPasswordLogin);
        assertFalse(changedPasswordLogin.path("data").path("user")
                .path("mustChangePassword").asBoolean());
        String changedToken = changedPasswordLogin.path("data").path("token").asText();
        assertSuccess(getJson("/api/student/stats", changedToken));

        assertSuccess(putJson("/api/sys/major/" + majorId, sysAdmin, Map.of(
                "collegeId", collegeId,
                "name", "跨校测试专业新版",
                "enabled", true
        )));
        JsonNode users = getJson("/api/sys/users?keyword=IT2026001", sysAdmin);
        assertEquals("跨校测试专业新版", users.path("data").get(0).path("major").asText());

        assertSuccess(postJson("/api/sys/major/" + majorId + "/toggle?enabled=false",
                sysAdmin, Map.of()));
        JsonNode protectedDelete = exchangeJson(
                HttpMethod.DELETE, "/api/sys/major/" + majorId, sysAdmin, null);
        assertEquals(400, protectedDelete.path("code").asInt());
        assertTrue(protectedDelete.path("msg").asText().contains("只能停用"));
    }

    @Test
    void schoolConfiguresCompetitionCategoriesWithoutSqlChanges() throws Exception {
        String systemAdmin = login("admin");
        String school = login("s001");
        String student = login("2023001");

        JsonNode categories = getJson("/api/sys/competition-categories", systemAdmin);
        assertSuccess(categories);
        assertTrue(containsCategory(categories.path("data"), "创新创业"));
        assertTrue(containsCategory(categories.path("data"), "学科专业"));
        assertTrue(containsCategory(categories.path("data"), "科技学术"));
        assertTrue(containsCategory(categories.path("data"), "技能"));
        assertTrue(containsCategory(categories.path("data"), "文体艺术"));
        assertFalse(containsCategory(categories.path("data"), "国际级"));

        JsonNode businessCatalog = getJson("/api/config/business-catalog", school);
        assertSuccess(businessCatalog);
        JsonNode statusCatalog = getJson("/api/config/status-catalog", student);
        assertSuccess(statusCatalog);
        assertEquals("待学院审核",
                statusLabel(statusCatalog.path("data").path("statusGroups"), "CREDIT", "PENDING_COLLEGE"));
        assertEquals("待学院核验",
                statusLabel(statusCatalog.path("data").path("statusGroups"), "AWARD", "PENDING_COLLEGE"));
        assertEquals(403, getJson("/api/config/technical-catalog", school).path("code").asInt());
        assertEquals(403, postJson("/api/sys/competition-categories", school,
                Map.of("name", "艺术实践", "sortOrder", 60)).path("code").asInt());
        assertEquals(403, getJson("/api/config/business-catalog", student).path("code").asInt());

        JsonNode createdCategory = postJson("/api/sys/competition-categories", systemAdmin,
                Map.of("name", "艺术实践", "sortOrder", 60));
        assertSuccess(createdCategory);
        long categoryId = createdCategory.path("data").path("id").asLong();
        assertEquals(400, postJson("/api/sys/competition-categories", systemAdmin,
                Map.of("name", "艺术实践", "sortOrder", 70)).path("code").asInt());

        JsonNode createdCompetition = postJson("/api/competition", school, Map.of(
                "name", "跨校类别配置测试竞赛",
                "category", "艺术实践",
                "level", "校级",
                "organizer", "测试教务处"
        ));
        assertSuccess(createdCompetition);
        long competitionId = createdCompetition.path("data").path("id").asLong();
        JsonNode attachment = uploadWork(
                "/api/competition/" + competitionId + "/attachment",
                school, "competition-rules.pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));
        assertSuccess(attachment);
        String attachmentPath = attachment.path("data").path("attachmentPath").asText();
        assertEquals("competition-rules.pdf", attachment.path("data").path("attachmentName").asText());
        assertEquals(404, getJson("/api/student/contest/" + competitionId, student)
                .path("code").asInt());
        assertSuccess(postJson("/api/competition/" + competitionId + "/publish?status=PUBLISHED",
                school, Map.of()));
        JsonNode publishedCompetition = getJson("/api/student/contest/" + competitionId, student);
        assertSuccess(publishedCompetition);
        assertEquals(attachmentPath,
                publishedCompetition.path("data").path("contest").path("attachmentPath").asText());
        assertEquals(HttpStatus.OK,
                exchangeBytes("/api/file?path=" + attachmentPath, student).getStatusCode());

        assertSuccess(putJson("/api/sys/competition-categories/" + categoryId, systemAdmin,
                Map.of("name", "艺术实践类", "sortOrder", 60)));
        JsonNode competitions = getJson("/api/competition/all", school);
        assertEquals("艺术实践类", findCompetitionCategory(competitions.path("data"), competitionId));

        assertSuccess(postJson("/api/sys/competition-categories/" + categoryId
                + "/toggle?enabled=false", systemAdmin, Map.of()));
        JsonNode disabledCategory = postJson("/api/competition", school, Map.of(
                "name", "停用类别测试竞赛",
                "category", "艺术实践类",
                "level", "校级"
        ));
        assertEquals(400, disabledCategory.path("code").asInt());
        assertTrue(disabledCategory.path("msg").asText().contains("已停用"));
    }

    @Test
    void legacyPendingSchoolAwardsAreApprovedByMigration() throws Exception {
        long teamId = insertPendingCollegeTeam(
                "历史获奖迁移-" + UUID.randomUUID().toString().substring(0, 8), 1L, 1L);
        executeSql("INSERT INTO comp_award(edition_id, team_id, award_level, award_rank, "
                + "certificate_path, status, audit_note) VALUES(2, " + teamId
                + ", '国家级一等奖', '一等奖', '/uploads/certificates/legacy.pdf', "
                + "'PENDING_SCHOOL', '学院核验通过')");
        long awardId = Long.parseLong(queryString(
                "SELECT id FROM comp_award WHERE team_id = " + teamId));

        runMigration("2026-11-23_simplify_award_flow.sql");

        assertEquals("APPROVED", queryString(
                "SELECT status FROM comp_award WHERE id = " + awardId));
        assertTrue(queryString("SELECT audit_note FROM comp_award WHERE id = " + awardId)
                .contains("历史待学校复核记录已按新流程认定为已核验"));

        runMigration("2026-11-23_simplify_award_flow.sql");
        assertEquals("1", queryString(
                "SELECT COUNT(*) FROM comp_award WHERE id = " + awardId + " AND status = 'APPROVED'"));
    }

    private String login(String username) throws Exception {
        JsonNode response = postJson("/api/auth/login", null,
                Map.of("username", username, "password", "1234"));
        assertSuccess(response);
        return response.path("data").path("token").asText();
    }

    private JsonNode getJson(String path, String token) throws Exception {
        return exchangeJson(HttpMethod.GET, path, token, null);
    }

    private JsonNode postJson(String path, String token, Object body) throws Exception {
        return exchangeJson(HttpMethod.POST, path, token, body);
    }

    private JsonNode putJson(String path, String token, Object body) throws Exception {
        return exchangeJson(HttpMethod.PUT, path, token, body);
    }

    private JsonNode exchangeJson(HttpMethod method, String path, String token, Object body) throws Exception {
        HttpHeaders headers = headers(token);
        if (body != null) headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> response = restTemplate.exchange(
                path, method, new HttpEntity<>(body, headers), String.class);
        assertNotNull(response.getBody());
        return objectMapper.readTree(response.getBody());
    }

    private JsonNode uploadWork(String path, String token, String fileName, byte[] bytes) throws Exception {
        HttpHeaders headers = headers(token);
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return fileName;
            }
        });
        ResponseEntity<String> response = restTemplate.exchange(
                path, HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
        assertNotNull(response.getBody());
        return objectMapper.readTree(response.getBody());
    }

    private JsonNode uploadImport(String path, String token, byte[] bytes,
                                  String initialPassword) throws Exception {
        HttpHeaders headers = headers(token);
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return "students.csv";
            }
        });
        if (initialPassword != null) body.add("initialPassword", initialPassword);
        ResponseEntity<String> response = restTemplate.exchange(
                path, HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
        assertNotNull(response.getBody());
        return objectMapper.readTree(response.getBody());
    }

    private ResponseEntity<byte[]> exchangeBytes(String path, String token) {
        return restTemplate.exchange(
                path, HttpMethod.GET, new HttpEntity<>(headers(token)), byte[].class);
    }

    private HttpHeaders headers(String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) headers.setBearerAuth(token);
        return headers;
    }

    private void assertSuccess(JsonNode response) {
        assertEquals(200, response.path("code").asInt(), response.toString());
    }

    private boolean containsTeam(JsonNode rows, long teamId) {
        for (JsonNode row : rows) {
            long id = row.has("teamId") ? row.path("teamId").asLong() : row.path("id").asLong();
            if (id == teamId) return true;
        }
        return false;
    }

    private void assertNoTeam(JsonNode rows, long teamId) {
        assertFalse(containsTeam(rows, teamId), "Unexpected team in list: " + rows);
    }

    private String memberStatus(JsonNode members, long userId) {
        for (JsonNode member : members) {
            if (member.path("userId").asLong() == userId) return member.path("status").asText();
        }
        return "";
    }

    private long findTaskId(JsonNode tasks, long teamId) {
        for (JsonNode task : tasks) {
            if (task.path("teamId").asLong() == teamId) return task.path("id").asLong();
        }
        return 0;
    }

    private JsonNode findTeam(JsonNode rows, long teamId) {
        for (JsonNode row : rows) {
            if (row.path("teamId").asLong() == teamId) return row;
        }
        return objectMapper.createObjectNode();
    }

    private JsonNode findMyTeam(JsonNode rows, long teamId) {
        for (JsonNode row : rows) {
            if (row.path("team").path("id").asLong() == teamId) return row;
        }
        return objectMapper.createObjectNode();
    }

    private List<JsonNode> findAssignments(JsonNode rows, long teamId) {
        List<JsonNode> result = new ArrayList<>();
        for (JsonNode row : rows) {
            if (row.path("teamId").asLong() == teamId) result.add(row);
        }
        return result;
    }

    private JsonNode findTeamByEdition(JsonNode rows, long editionId) {
        for (JsonNode row : rows) {
            if (row.path("editionId").asLong() == editionId) return row;
        }
        return objectMapper.createObjectNode();
    }

    private JsonNode findCredit(JsonNode rows, long creditId) {
        for (JsonNode row : rows) {
            if (row.path("id").asLong() == creditId) return row;
        }
        return objectMapper.createObjectNode();
    }

    private JsonNode findAward(JsonNode rows, long awardId) {
        for (JsonNode row : rows) {
            if (row.path("id").asLong() == awardId) return row;
        }
        return objectMapper.createObjectNode();
    }

    private boolean containsNotice(JsonNode notices, String title) {
        for (JsonNode notice : notices) {
            if (title.equals(notice.path("title").asText())) return true;
        }
        return false;
    }

    private boolean containsMessage(JsonNode messages, String title) {
        for (JsonNode message : messages) {
            if (title.equals(message.path("title").asText())) return true;
        }
        return false;
    }

    private boolean containsWorkTeam(JsonNode response, long teamId) {
        for (JsonNode team : response.path("data")) {
            if (team.path("teamId").asLong() == teamId) return true;
        }
        return false;
    }

    private boolean containsCategory(JsonNode categories, String name) {
        for (JsonNode category : categories) {
            if (name.equals(category.path("name").asText())) return true;
        }
        return false;
    }

    private String findCompetitionCategory(JsonNode competitions, long competitionId) {
        for (JsonNode competition : competitions) {
            if (competition.path("id").asLong() == competitionId) {
                return competition.path("category").asText();
            }
        }
        return "";
    }

    private String statusLabel(JsonNode groups, String entity, String code) {
        for (JsonNode group : groups) {
            if (!entity.equals(group.path("code").asText())) continue;
            for (JsonNode option : group.path("options")) {
                if (code.equals(option.path("value").asText())) {
                    return option.path("label").asText();
                }
            }
        }
        return "";
    }

    private static void initializeDatabase() throws Exception {
        Class.forName("com.mysql.cj.jdbc.Driver");
        try (Connection connection = DriverManager.getConnection(ADMIN_URL, DB_USER, DB_PASSWORD);
             Statement statement = connection.createStatement()) {
            statement.execute("DROP DATABASE IF EXISTS `" + DATABASE + "`");
            String initSql = Files.readString(
                    Path.of("../sql/init.sql").toAbsolutePath().normalize(),
                    StandardCharsets.UTF_8
            ).replace("competition_system", DATABASE);
            statement.execute(initSql);
        }
        uploadDir = Files.createTempDirectory("competition-system-integration-uploads-");
    }

    private static String databaseUrl() {
        return "jdbc:mysql://" + DB_HOST + ":" + DB_PORT + "/" + DATABASE
                + "?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"
                + "&allowPublicKeyRetrieval=true&useSSL=false";
    }

    private long insertPendingCollegeTeam(String name, long leaderId, long collegeId) throws Exception {
        try (Connection connection = DriverManager.getConnection(databaseUrl(), DB_USER, DB_PASSWORD);
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO comp_team(edition_id,team_name,leader_id,college_id,status,teacher_id,teacher_confirm) "
                             + "VALUES(2,?,?,?,'PENDING_COLLEGE',10,1)",
                     Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setLong(2, leaderId);
            statement.setLong(3, collegeId);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private void executeSql(String sql) throws Exception {
        try (Connection connection = DriverManager.getConnection(databaseUrl(), DB_USER, DB_PASSWORD);
             Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private long countSql(String sql) throws Exception {
        try (Connection connection = DriverManager.getConnection(databaseUrl(), DB_USER, DB_PASSWORD);
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getLong(1);
        }
    }

    private String queryString(String sql) throws Exception {
        try (Connection connection = DriverManager.getConnection(databaseUrl(), DB_USER, DB_PASSWORD);
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            assertTrue(result.next());
            return result.getString(1);
        }
    }

    private void runMigration(String fileName) throws Exception {
        String sql = Files.readString(
                Path.of("../sql/migrations", fileName).toAbsolutePath().normalize(),
                StandardCharsets.UTF_8
        );
        executeSql(sql);
    }
}
