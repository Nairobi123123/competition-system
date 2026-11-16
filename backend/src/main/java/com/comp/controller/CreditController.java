package com.comp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.*;
import com.comp.mapper.*;
import com.comp.service.CreditService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/credit")
@RequiredArgsConstructor
public class CreditController {

    private final CreditService creditService;
    private final CompCreditRuleMapper ruleMapper;
    private final CompAwardMapper awardMapper;
    private final CompCreditAppMapper creditMapper;
    private final CompTeamMapper teamMapper;
    private final CompEditionMapper editionMapper;
    private final CompetitionMapper competitionMapper;

    // 1. 获取学分规则
    @GetMapping("/rules")
    public Result<?> rules() {
        return Result.ok(ruleMapper.selectList(null));
    }

    // 2. 学生发起申请（兼容校内与校外）
    @PostMapping("/apply")
    public Result<?> apply(@RequestBody Map<String, Object> body) {
        // 如果前端传了 awardId，说明是校内统赛（走原有逻辑）
        if (body.get("awardId") != null) {
            Long awardId = Long.valueOf(body.get("awardId").toString());
            BigDecimal creditApply = new BigDecimal(body.get("creditApply").toString());
            return creditService.apply(awardId, creditApply);
        }
        // 如果没传 awardId，说明是学生自己填的校外比赛
        // 如果没传 awardId，说明是学生自己填的校外比赛
        else {
            String compName = body.get("compName") != null ? body.get("compName").toString() : "";
            String awardLevel = body.get("awardLevel") != null ? body.get("awardLevel").toString() : "";
            String certPath = body.get("certificatePath") != null ? body.get("certificatePath").toString() : "";

            // 接收前端传来的证书时间
            String certDate = body.get("certDate") != null ? body.get("certDate").toString() : "";
            if (certDate.isEmpty()) return Result.fail("请选择证书获取时间");

            // 核心防重：查同名比赛 AND 同日期
            Long duplicate = creditMapper.selectCount(new LambdaQueryWrapper<CompCreditApp>()
                    .eq(CompCreditApp::getUserId, UserContext.userId())
                    .like(CompCreditApp::getAuditNote, compName)
                    .like(CompCreditApp::getAuditNote, certDate) // 同时匹配时间
                    .notIn(CompCreditApp::getStatus, "REJECTED"));

            if (duplicate > 0) {
                return Result.fail("您已提交过该竞赛（" + certDate + "获取的证书）的学分申请，请勿重复提交！");
            }

            CompCreditApp app = new CompCreditApp();
            app.setUserId(UserContext.userId());
            app.setCreditApply(new BigDecimal("2.0"));
            app.setStatus("PENDING_COLLEGE");

            // 存入库的格式：【校外】比赛名 | 等级 | 证书日期:xxxx | 证书路径
            String note = "【校外】" + compName + " | " + awardLevel + " | 证书日期:" + certDate + " | 证书:" + certPath;
            app.setAuditNote(note);
            app.setCreateTime(java.time.LocalDateTime.now());
            creditMapper.insert(app);

            return Result.ok("校外申请已提交");
        }
    }

    // 3. 我的申请
    @GetMapping("/my")
    public Result<?> my() {
        return creditService.my();
    }

    // 4. 学院/学校审核接口
    @GetMapping("/pending-college")
    public Result<List<Map<String, Object>>> pendingCollege() {
        return creditService.pendingCollege();
    }

    @PostMapping("/{id}/audit-college")
    public Result<?> auditCollege(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return creditService.auditCollege(id, body);
    }

    @GetMapping("/pending-school")
    public Result<List<Map<String, Object>>> pendingSchool() {
        return creditService.pendingSchool();
    }

    @PostMapping("/{id}/audit-school")
    public Result<?> auditSchool(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return creditService.auditSchool(id, body);
    }

    // 5. 学生端下拉框：获取可以申请的获奖记录
    @GetMapping("/my-awards")
    public Result<?> myAwards() {
        // 查该学生的所有获奖（且状态为APPROVED）
        List<CompAward> awards = awardMapper.selectList(new LambdaQueryWrapper<CompAward>()
                .inSql(CompAward::getTeamId, "SELECT team_id FROM comp_team_member WHERE user_id = " + UserContext.userId())
                .eq(CompAward::getStatus, "APPROVED"));

        return Result.ok(awards.stream().map(a -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", a.getId());
            map.put("awardLevel", a.getAwardLevel());
            map.put("status", a.getStatus());
            // 查规则塞学分，前端好展示
            CompCreditRule rule = ruleMapper.selectOne(new LambdaQueryWrapper<CompCreditRule>()
                    .eq(CompCreditRule::getAwardLevel, a.getAwardLevel()).last("limit 1"));
            map.put("creditValue", rule != null ? rule.getCreditValue() : 2.0);

            // 查竞赛名，前端好展示
            CompEdition edition = editionMapper.selectById(a.getEditionId());
            if (edition != null) {
                Competition comp = competitionMapper.selectById(edition.getCompetitionId());
                if (comp != null) map.put("compName", comp.getName());
            }
            return map;
        }).collect(Collectors.toList()));
    }
    // 6. 获取竞赛与届次级联筛选字典
    @GetMapping("/competition/filter-options")
    public Result<?> filterOptions() {
        // 1. 查出竞赛库所有有效竞赛（已发布的）
        List<Competition> comps = competitionMapper.selectList(new LambdaQueryWrapper<Competition>()
                .eq(Competition::getStatus, "PUBLISHED"));

        // 2. 查出所有届次
        List<CompEdition> editions = editionMapper.selectList(null);

        // 3. 组装成级联格式返回给前端
        List<Map<String, Object>> result = comps.stream().map(c -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", c.getId());
            map.put("name", c.getName());

            // 把属于这个竞赛的届次全找出来
            List<Map<String, Object>> eds = editions.stream()
                    .filter(e -> Objects.equals(e.getCompetitionId(), c.getId()))
                    .map(e -> {
                        Map<String, Object> edMap = new HashMap<>();
                        edMap.put("id", e.getId());
                        edMap.put("name", e.getEditionName());
                        return edMap;
                    }).collect(Collectors.toList());
            map.put("editions", eds);
            return map;
        }).collect(Collectors.toList());

        return Result.ok(result);
    }

}