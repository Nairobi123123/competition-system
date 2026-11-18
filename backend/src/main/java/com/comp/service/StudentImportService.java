package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompCollege;
import com.comp.entity.CompMajor;
import com.comp.entity.CompUser;
import com.comp.mapper.CompCollegeMapper;
import com.comp.mapper.CompMajorMapper;
import com.comp.mapper.CompUserMapper;
import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StudentImportService {

    private static final int MAX_ROWS = 5000;
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    private static final List<String> HEADERS = List.of(
            "学号", "姓名", "学院", "专业", "年级", "班级", "手机号", "邮箱");
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final CompUserMapper userMapper;
    private final CompCollegeMapper collegeMapper;
    private final CompMajorMapper majorMapper;
    private final PasswordService passwordService;
    private final WorkflowService workflowService;

    public byte[] template(String format) throws IOException {
        requireAdmin();
        String normalized = format == null ? "xlsx" : format.toLowerCase(Locale.ROOT);
        if ("csv".equals(normalized)) {
            String csv = "\uFEFF" + String.join(",", HEADERS) + "\r\n"
                    + "2026001,张三,软件学院,软件工程,2026,软工2601,13800000000,zhangsan@example.com\r\n";
            return csv.getBytes(StandardCharsets.UTF_8);
        }
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("学生导入模板");
            Row header = sheet.createRow(0);
            for (int i = 0; i < HEADERS.size(); i++) {
                header.createCell(i).setCellValue(HEADERS.get(i));
                sheet.setColumnWidth(i, 18 * 256);
            }
            Row example = sheet.createRow(1);
            String[] values = {
                    "2026001", "张三", "软件学院", "软件工程", "2026",
                    "软工2601", "13800000000", "zhangsan@example.com"
            };
            for (int i = 0; i < values.length; i++) example.createCell(i).setCellValue(values[i]);
            workbook.write(output);
            return output.toByteArray();
        }
    }

    public Result<ImportPreview> preview(MultipartFile file) throws IOException {
        requireAdmin();
        ValidationResult validation = validate(file);
        return Result.ok(new ImportPreview(
                validation.totalRows(), validation.validRows().size(),
                validation.errors().size(), validation.errors()));
    }

    @Transactional
    public Result<ImportResult> importStudents(MultipartFile file, String initialPassword)
            throws IOException {
        requireAdmin();
        if (initialPassword == null || initialPassword.length() < 8
                || initialPassword.length() > 32) {
            return Result.fail("统一初始密码长度应为 8 至 32 位");
        }
        ValidationResult validation = validate(file);
        String passwordHash = passwordService.encode(initialPassword);
        for (StudentInput input : validation.validRows()) {
            CompUser student = new CompUser();
            student.setUsername(input.username());
            student.setPassword(passwordHash);
            student.setRealName(input.realName());
            student.setCollegeId(input.collegeId());
            student.setMajorId(input.majorId());
            student.setMajor(input.majorName());
            student.setGrade(input.grade());
            student.setClassName(blankToNull(input.className()));
            student.setPhone(blankToNull(input.phone()));
            student.setEmail(blankToNull(input.email()));
            student.setUserType("STUDENT");
            student.setStatus(1);
            student.setTokenVersion(0);
            student.setMustChangePassword(1);
            student.setCreateTime(LocalDateTime.now());
            userMapper.insert(student);
        }
        int created = validation.validRows().size();
        int skipped = validation.errors().size();
        String fileName = file == null ? "" : safeFileName(file.getOriginalFilename());
        workflowService.record("批量导入学生", "USER", null,
                "文件：" + fileName + "；成功：" + created + "；跳过：" + skipped);
        return Result.ok(new ImportResult(created, skipped, validation.errors()));
    }

    private ValidationResult validate(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("请选择导入文件");
        if (file.getSize() > MAX_FILE_SIZE) throw new IllegalArgumentException("导入文件不能超过 10 MB");
        List<StudentInput> inputs = parse(file);
        if (inputs.size() > MAX_ROWS) {
            throw new IllegalArgumentException("单次最多导入 5000 行学生数据");
        }

        List<CompCollege> colleges = collegeMapper.selectList(
                new LambdaQueryWrapper<CompCollege>().eq(CompCollege::getEnabled, 1));
        Map<String, List<CompCollege>> collegesByName = colleges.stream()
                .collect(Collectors.groupingBy(item -> item.getName().trim()));
        List<CompMajor> majors = majorMapper.selectList(
                new LambdaQueryWrapper<CompMajor>().eq(CompMajor::getEnabled, 1));
        Map<String, CompMajor> majorsByKey = majors.stream().collect(Collectors.toMap(
                item -> majorKey(item.getCollegeId(), item.getName()),
                Function.identity(), (first, ignored) -> first));

        Map<String, Long> usernameCounts = inputs.stream()
                .map(StudentInput::username)
                .filter(name -> !name.isBlank())
                .map(name -> name.toLowerCase(Locale.ROOT))
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        Set<String> candidateNames = usernameCounts.keySet();
        Set<String> existingUsernames = candidateNames.isEmpty() ? Set.of()
                : userMapper.selectList(new LambdaQueryWrapper<CompUser>()
                        .in(CompUser::getUsername, candidateNames))
                .stream().map(CompUser::getUsername)
                .filter(Objects::nonNull)
                .map(name -> name.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        List<StudentInput> valid = new ArrayList<>();
        List<ImportError> errors = new ArrayList<>();
        for (StudentInput input : inputs) {
            List<String> reasons = new ArrayList<>();
            validateRequired(input, reasons);
            String usernameKey = input.username().toLowerCase(Locale.ROOT);
            if (!usernameKey.isBlank() && usernameCounts.getOrDefault(usernameKey, 0L) > 1) {
                reasons.add("文件内学号重复");
            }
            if (!usernameKey.isBlank() && existingUsernames.contains(usernameKey)) {
                reasons.add("学号已存在");
            }
            List<CompCollege> matchedColleges = collegesByName.getOrDefault(
                    input.collegeName(), List.of());
            CompCollege college = matchedColleges.size() == 1 ? matchedColleges.get(0) : null;
            if (college == null) {
                reasons.add(matchedColleges.isEmpty()
                        ? "学院不存在或已停用" : "学院名称存在多条启用记录，请先清理组织数据");
            }
            CompMajor major = college == null ? null
                    : majorsByKey.get(majorKey(college.getId(), input.majorName()));
            if (major == null && college != null) reasons.add("专业不存在、已停用或不属于该学院");
            if (!input.phone().isBlank() && !input.phone().matches("[0-9+\\- ]{6,20}")) {
                reasons.add("手机号格式不正确");
            }
            if (!input.email().isBlank() && !EMAIL_PATTERN.matcher(input.email()).matches()) {
                reasons.add("邮箱格式不正确");
            }
            if (reasons.isEmpty() && college != null && major != null) {
                valid.add(input.withOrganization(college.getId(), major.getId(), major.getName()));
            } else {
                errors.add(new ImportError(input.rowNumber(), input.username(),
                        input.realName(), List.copyOf(reasons)));
            }
        }
        return new ValidationResult(inputs.size(), valid, errors);
    }

    private void validateRequired(StudentInput input, List<String> reasons) {
        if (input.username().isBlank() || input.username().length() > 64) {
            reasons.add("学号不能为空且不能超过 64 个字符");
        }
        if (input.realName().isBlank() || input.realName().length() > 32) {
            reasons.add("姓名不能为空且不能超过 32 个字符");
        }
        if (input.collegeName().isBlank()) reasons.add("学院不能为空");
        if (input.majorName().isBlank()) reasons.add("专业不能为空");
        if (!input.grade().matches("\\d{4}")) reasons.add("年级必须是四位数字");
        if (input.className().length() > 64) reasons.add("班级不能超过 64 个字符");
        if (input.phone().length() > 20) reasons.add("手机号不能超过 20 个字符");
        if (input.email().length() > 64) reasons.add("邮箱不能超过 64 个字符");
    }

    private List<StudentInput> parse(MultipartFile file) throws IOException {
        String name = safeFileName(file.getOriginalFilename()).toLowerCase(Locale.ROOT);
        if (name.endsWith(".csv")) return parseCsv(file.getBytes());
        if (name.endsWith(".xlsx")) return parseXlsx(file.getBytes());
        throw new IllegalArgumentException("仅支持 .xlsx 或 UTF-8 编码的 .csv 文件");
    }

    private List<StudentInput> parseCsv(byte[] bytes) throws IOException {
        String content = new String(bytes, StandardCharsets.UTF_8);
        if (!content.isEmpty() && content.charAt(0) == '\uFEFF') content = content.substring(1);
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .build();
        try (CSVParser parser = CSVParser.parse(content, format)) {
            requireHeaders(parser.getHeaderMap());
            List<StudentInput> rows = new ArrayList<>();
            for (CSVRecord record : parser) {
                if (rowBlank(record)) continue;
                rows.add(toInput((int) record.getRecordNumber(),
                        field(record, "学号"), field(record, "姓名"), field(record, "学院"),
                        field(record, "专业"), field(record, "年级"), field(record, "班级"),
                        field(record, "手机号"), field(record, "邮箱")));
            }
            return rows;
        }
    }

    private List<StudentInput> parseXlsx(byte[] bytes) throws IOException {
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            if (workbook.getNumberOfSheets() == 0) throw new IllegalArgumentException("Excel 中没有工作表");
            Sheet sheet = workbook.getSheetAt(0);
            Row headerRow = sheet.getRow(sheet.getFirstRowNum());
            if (headerRow == null) throw new IllegalArgumentException("Excel 缺少表头");
            DataFormatter formatter = new DataFormatter();
            Map<String, Integer> headerIndexes = new HashMap<>();
            for (Cell cell : headerRow) {
                String value = formatter.formatCellValue(cell).trim();
                if (!value.isBlank()) headerIndexes.put(value, cell.getColumnIndex());
            }
            requireHeaders(headerIndexes);
            List<StudentInput> rows = new ArrayList<>();
            for (int index = headerRow.getRowNum() + 1; index <= sheet.getLastRowNum(); index++) {
                Row row = sheet.getRow(index);
                if (row == null) continue;
                Map<String, String> values = new HashMap<>();
                for (String header : HEADERS) {
                    Cell cell = row.getCell(headerIndexes.get(header));
                    values.put(header, cell == null ? "" : formatter.formatCellValue(cell).trim());
                }
                if (values.values().stream().allMatch(String::isBlank)) continue;
                rows.add(toInput(index + 1, values.get("学号"), values.get("姓名"),
                        values.get("学院"), values.get("专业"), values.get("年级"),
                        values.get("班级"), values.get("手机号"), values.get("邮箱")));
            }
            return rows;
        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalArgumentException("Excel 文件无法读取，请使用下载的模板重新填写", exception);
        }
    }

    private StudentInput toInput(int rowNumber, String username, String realName,
                                 String collegeName, String majorName, String grade,
                                 String className, String phone, String email) {
        return new StudentInput(rowNumber, trim(username), trim(realName),
                trim(collegeName), trim(majorName), trim(grade), trim(className),
                trim(phone), trim(email), null, null, null);
    }

    private void requireHeaders(Map<String, ?> headers) {
        List<String> missing = HEADERS.stream().filter(header -> !headers.containsKey(header)).toList();
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("导入模板缺少列：" + String.join("、", missing));
        }
    }

    private boolean rowBlank(CSVRecord record) {
        for (int i = 0; i < record.size(); i++) {
            if (!trim(record.get(i)).isBlank()) return false;
        }
        return true;
    }

    private String field(CSVRecord record, String header) {
        return record.isMapped(header) ? record.get(header) : "";
    }

    private String majorKey(Long collegeId, String name) {
        return collegeId + "|" + trim(name);
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private String safeFileName(String value) {
        if (value == null) return "";
        return value.replace('\\', '/').replaceAll(".*/", "");
    }

    private void requireAdmin() {
        if (!UserContext.is("SYS_ADMIN")) {
            throw new SecurityException("仅系统管理员可以导入学生账号");
        }
    }

    private record ValidationResult(
            int totalRows,
            List<StudentInput> validRows,
            List<ImportError> errors
    ) {
    }

    private record StudentInput(
            int rowNumber,
            String username,
            String realName,
            String collegeName,
            String majorName,
            String grade,
            String className,
            String phone,
            String email,
            Long collegeId,
            Long majorId,
            String normalizedMajorName
    ) {
        private StudentInput withOrganization(Long collegeId, Long majorId, String majorName) {
            return new StudentInput(rowNumber, username, realName, collegeName, majorName,
                    grade, className, phone, email, collegeId, majorId, majorName);
        }
    }

    public record ImportError(
            int rowNumber,
            String username,
            String realName,
            List<String> reasons
    ) {
    }

    public record ImportPreview(
            int totalRows,
            int validRows,
            int invalidRows,
            List<ImportError> errors
    ) {
    }

    public record ImportResult(
            int created,
            int skipped,
            List<ImportError> errors
    ) {
    }
}
