package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.UserContext;
import com.comp.entity.CompEdition;
import com.comp.entity.CompEditionQuota;
import com.comp.entity.CompEditionRuleVersion;
import com.comp.entity.CompEditionScope;
import com.comp.entity.CompTeam;
import com.comp.mapper.CompEditionMapper;
import com.comp.mapper.CompEditionQuotaMapper;
import com.comp.mapper.CompEditionRuleVersionMapper;
import com.comp.mapper.CompEditionScopeMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class RuleVersionService {

    private final CompEditionRuleVersionMapper versionMapper;
    private final CompEditionScopeMapper scopeMapper;
    private final CompEditionQuotaMapper quotaMapper;
    private final CompEditionMapper editionMapper;
    private final ObjectMapper objectMapper;

    @Transactional
    public RuleSnapshot currentRule(Long editionId) {
        CompEditionRuleVersion version = versionMapper.selectOne(
                new LambdaQueryWrapper<CompEditionRuleVersion>()
                        .eq(CompEditionRuleVersion::getEditionId, editionId)
                        .eq(CompEditionRuleVersion::getActive, 1)
                        .orderByDesc(CompEditionRuleVersion::getVersionNo)
                        .last("limit 1"));
        if (version == null) return snapshotFromCurrentEdition(editionId);
        return parse(version);
    }

    public RuleSnapshot teamRule(Long editionId, Long ruleVersionId) {
        if (ruleVersionId == null) return currentRule(editionId);
        CompEditionRuleVersion version = versionMapper.selectById(ruleVersionId);
        if (version == null || !editionId.equals(version.getEditionId())) return currentRule(editionId);
        return parse(version);
    }

    public Map<Long, Integer> teamReviewExpertCounts(List<CompTeam> teams) {
        if (teams.isEmpty()) return Map.of();
        Set<Long> versionIds = teams.stream().map(CompTeam::getRuleVersionId)
                .filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toSet());
        Set<Long> editionIds = teams.stream().map(CompTeam::getEditionId)
                .filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toSet());
        Map<Long, CompEditionRuleVersion> versions = versionIds.isEmpty() ? Map.of()
                : versionMapper.selectBatchIds(versionIds).stream()
                .collect(java.util.stream.Collectors.toMap(CompEditionRuleVersion::getId, item -> item));
        Map<Long, CompEdition> editions = editionIds.isEmpty() ? Map.of()
                : editionMapper.selectBatchIds(editionIds).stream()
                .collect(java.util.stream.Collectors.toMap(CompEdition::getId, item -> item));
        Map<Long, Integer> result = new LinkedHashMap<>();
        for (CompTeam team : teams) {
            CompEdition edition = team.getEditionId() == null ? null : editions.get(team.getEditionId());
            int fallback = edition == null || edition.getReviewExpertCount() == null
                    ? 1 : edition.getReviewExpertCount();
            CompEditionRuleVersion version = team.getRuleVersionId() == null
                    ? null : versions.get(team.getRuleVersionId());
            if (version == null || !java.util.Objects.equals(team.getEditionId(), version.getEditionId())) {
                result.put(team.getId(), Math.max(1, fallback));
                continue;
            }
            try {
                JsonNode json = objectMapper.readTree(version.getRuleJson());
                result.put(team.getId(), Math.max(1,
                        snapshotInt(json, "reviewExpertCount", fallback)));
            } catch (Exception exception) {
                throw new IllegalStateException("资格规则版本数据损坏: " + version.getId(), exception);
            }
        }
        return result;
    }

    @Transactional
    public RuleSnapshot createSnapshot(Long editionId, boolean crossCollegeAllowed,
                                       int maxCompetitionsPerStudent,
                                       int isTeam,
                                       int minTeamSize,
                                       int maxTeamSize,
                                       int reviewExpertCount,
                                       LocalDateTime workEnd,
                                       List<Long> collegeIds,
                                       List<String> majors,
                                       List<String> grades,
                                       Map<Long, Integer> quotas) {
        CompEditionRuleVersion latest = versionMapper.selectOne(
                new LambdaQueryWrapper<CompEditionRuleVersion>()
                        .eq(CompEditionRuleVersion::getEditionId, editionId)
                        .orderByDesc(CompEditionRuleVersion::getVersionNo)
                        .last("limit 1"));
        int nextVersion = latest == null ? 1 : latest.getVersionNo() + 1;
        if (latest != null) {
            versionMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<CompEditionRuleVersion>()
                    .eq(CompEditionRuleVersion::getEditionId, editionId)
                    .eq(CompEditionRuleVersion::getActive, 1)
                    .set(CompEditionRuleVersion::getActive, 0));
        }
        ObjectNode json = objectMapper.createObjectNode();
        json.put("crossCollegeAllowed", crossCollegeAllowed);
        json.put("maxCompetitionsPerStudent", maxCompetitionsPerStudent);
        json.put("isTeam", isTeam);
        json.put("minTeamSize", minTeamSize);
        json.put("maxTeamSize", maxTeamSize);
        json.put("reviewExpertCount", reviewExpertCount);
        if (workEnd == null) {
            json.putNull("workEnd");
        } else {
            json.put("workEnd", workEnd.toString());
        }
        json.set("eligibleCollegeIds", objectMapper.valueToTree(collegeIds));
        json.set("eligibleMajors", objectMapper.valueToTree(majors));
        json.set("eligibleGrades", objectMapper.valueToTree(grades));
        ObjectNode quotaNode = json.putObject("quotas");
        quotas.forEach((collegeId, quota) -> quotaNode.put(String.valueOf(collegeId), quota));

        CompEditionRuleVersion version = new CompEditionRuleVersion();
        version.setEditionId(editionId);
        version.setVersionNo(nextVersion);
        version.setActive(1);
        version.setRuleJson(json.toString());
        version.setCreatedBy(UserContext.userId());
        version.setCreateTime(LocalDateTime.now());
        versionMapper.insert(version);
        return parse(version);
    }

    @Transactional
    public RuleSnapshot createSnapshotFromCurrentEdition(Long editionId) {
        CompEdition edition = editionMapper.selectById(editionId);
        if (edition == null) throw new IllegalArgumentException("竞赛届次不存在");
        List<CompEditionScope> scopes = scopeMapper.selectList(
                new LambdaQueryWrapper<CompEditionScope>()
                        .eq(CompEditionScope::getEditionId, editionId));
        List<CompEditionQuota> quotaRows = quotaMapper.selectList(
                new LambdaQueryWrapper<CompEditionQuota>()
                        .eq(CompEditionQuota::getEditionId, editionId));
        Map<Long, Integer> quotas = new LinkedHashMap<>();
        quotaRows.forEach(row -> quotas.put(row.getCollegeId(), row.getQuota()));
        return createSnapshot(
                editionId,
                edition.getCrossCollegeAllowed() != null && edition.getCrossCollegeAllowed() == 1,
                edition.getMaxCompetitionsPerStudent() == null
                        ? 0 : edition.getMaxCompetitionsPerStudent(),
                edition.getIsTeam() == null ? 1 : edition.getIsTeam(),
                edition.getMinTeamSize() == null ? 1 : edition.getMinTeamSize(),
                edition.getMaxTeamSize() == null ? 3 : edition.getMaxTeamSize(),
                edition.getReviewExpertCount() == null ? 1 : edition.getReviewExpertCount(),
                edition.getWorkEnd(),
                scopes.stream().filter(scope -> "COLLEGE".equals(scope.getScopeType()))
                        .map(scope -> Long.valueOf(scope.getScopeValue())).toList(),
                scopes.stream().filter(scope -> "MAJOR".equals(scope.getScopeType()))
                        .map(CompEditionScope::getScopeValue).toList(),
                scopes.stream().filter(scope -> "GRADE".equals(scope.getScopeType()))
                        .map(CompEditionScope::getScopeValue).toList(),
                quotas
        );
    }

    private RuleSnapshot snapshotFromCurrentEdition(Long editionId) {
        return createSnapshotFromCurrentEdition(editionId);
    }

    private RuleSnapshot parse(CompEditionRuleVersion version) {
        try {
            JsonNode json = objectMapper.readTree(version.getRuleJson());
            CompEdition edition = editionMapper.selectById(version.getEditionId());
            Set<Long> colleges = new LinkedHashSet<>();
            for (JsonNode value : json.path("eligibleCollegeIds")) {
                colleges.add(snapshotLong(value, 0L));
            }
            Set<String> majors = new LinkedHashSet<>();
            for (JsonNode value : json.path("eligibleMajors")) {
                String text = scalarText(value);
                if (!text.isBlank()) majors.add(text);
            }
            Set<String> grades = new LinkedHashSet<>();
            for (JsonNode value : json.path("eligibleGrades")) {
                String text = scalarText(value);
                if (!text.isBlank()) grades.add(text);
            }
            Map<Long, Integer> quotas = new LinkedHashMap<>();
            json.path("quotas").fields().forEachRemaining(entry ->
                    quotas.put(Long.valueOf(scalarText(objectMapper.valueToTree(entry.getKey()))),
                            snapshotInt(entry.getValue(), 0)));
            return new RuleSnapshot(
                    version.getId(),
                    version.getVersionNo(),
                    snapshotBoolean(json.get("crossCollegeAllowed"), false),
                    snapshotInt(json.get("maxCompetitionsPerStudent"), 0),
                    snapshotInt(json, "isTeam",
                            edition == null || edition.getIsTeam() == null
                                    ? 1 : edition.getIsTeam()) == 0 ? 0 : 1,
                    Math.max(1, snapshotInt(json, "minTeamSize",
                            edition == null || edition.getMinTeamSize() == null
                                    ? 1 : edition.getMinTeamSize())),
                    Math.max(1, snapshotInt(json, "maxTeamSize",
                            edition == null || edition.getMaxTeamSize() == null
                                    ? 3 : edition.getMaxTeamSize())),
                    Math.max(1, snapshotInt(json, "reviewExpertCount",
                            edition == null || edition.getReviewExpertCount() == null
                                    ? 1 : edition.getReviewExpertCount())),
                    snapshotWorkEnd(json, edition),
                    colleges,
                    majors,
                    grades,
                    quotas
            );
        } catch (Exception e) {
            throw new IllegalStateException("资格规则版本数据损坏: " + version.getId(), e);
        }
    }

    private int snapshotInt(JsonNode json, String field, int fallback) {
        return snapshotInt(json.get(field), fallback);
    }

    private int snapshotInt(JsonNode node, int fallback) {
        if (node == null || node.isNull()) return fallback;
        try {
            return Integer.parseInt(scalarText(node));
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private long snapshotLong(JsonNode node, long fallback) {
        if (node == null || node.isNull()) return fallback;
        try {
            return Long.parseLong(scalarText(node));
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private boolean snapshotBoolean(JsonNode node, boolean fallback) {
        if (node == null || node.isNull()) return fallback;
        String text = scalarText(node);
        if ("true".equalsIgnoreCase(text) || "1".equals(text)) return true;
        if ("false".equalsIgnoreCase(text) || "0".equals(text)) return false;
        return fallback;
    }

    private String scalarText(JsonNode node) {
        if (node == null || node.isNull()) return "";
        String text = node.asText().trim();
        while (text.length() >= 2 && text.startsWith("\"") && text.endsWith("\"")) {
            text = text.substring(1, text.length() - 1).trim();
        }
        return text;
    }

    private LocalDateTime snapshotWorkEnd(JsonNode json, CompEdition edition) {
        JsonNode value = json.get("workEnd");
        if (value == null || value.isNull()) {
            return edition == null ? null : edition.getWorkEnd();
        }
        String text = value.asText();
        if (text == null || text.isBlank() || "null".equalsIgnoreCase(text.trim())) {
            return null;
        }
        try {
            return LocalDateTime.parse(text.trim());
        } catch (Exception exception) {
            throw new IllegalStateException("规则版本中的作品截止时间格式损坏", exception);
        }
    }

    public record RuleSnapshot(
            Long id,
            int versionNo,
            boolean crossCollegeAllowed,
            int maxCompetitionsPerStudent,
            int isTeam,
            int minTeamSize,
            int maxTeamSize,
            int reviewExpertCount,
            LocalDateTime workEnd,
            Set<Long> eligibleCollegeIds,
            Set<String> eligibleMajors,
            Set<String> eligibleGrades,
            Map<Long, Integer> quotas
    ) {
    }
}
