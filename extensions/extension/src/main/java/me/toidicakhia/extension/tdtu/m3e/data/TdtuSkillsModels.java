package me.toidicakhia.extension.tdtu.m3e.data;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pure-Java immutable models, defensive JSON parsers, asset URL normalizer, and Base64 payload
 * stripper for the TDTU ELearning - Skills (Môn Kỹ Năng) LMS.
 */
@SuppressWarnings("unused")
public final class TdtuSkillsModels {

    public static final String SKILLS_BASE_URL = "https://elearning-ability.tdtu.edu.vn";

    private static final int BASE64_STRIP_MAX_DEPTH = 4;
    private static final Set<String> BASE64_IMAGE_KEYS;

    static {
        Set<String> keys = new HashSet<>();
        keys.add("imagecourse");
        keys.add("imagecoursejson");
        keys.add("base64image");
        BASE64_IMAGE_KEYS = Collections.unmodifiableSet(keys);
    }

    private TdtuSkillsModels() {
    }

    // -------------------------------------------------------------------------
    // Immutable Models
    // -------------------------------------------------------------------------

    public static final class SkillsAnnouncement {
        public final long id;
        public final String title;
        public final String contentHtml;
        public final String postDateStr;
        public final String courseIds;
        public final String semester;
        public final String academicYear;
        public final String term;

        public SkillsAnnouncement(
                long id,
                String title,
                String contentHtml,
                String postDateStr,
                String courseIds,
                String semester,
                String academicYear,
                String term
        ) {
            this.id = id;
            this.title = safe(title);
            this.contentHtml = safe(contentHtml);
            this.postDateStr = safe(postDateStr);
            this.courseIds = safe(courseIds);
            this.semester = safe(semester);
            this.academicYear = safe(academicYear);
            this.term = safe(term);
        }
    }

    public static final class SkillsSubject {
        public final String subjectId;
        public final String subjectName;
        public final String subjectNameEn;
        public final int periodCount;
        public final String targetHtml;
        public final String imageUrl;
        public final boolean enrolled;

        public SkillsSubject(
                String subjectId,
                String subjectName,
                String subjectNameEn,
                int periodCount,
                String targetHtml,
                String imageUrl,
                boolean enrolled
        ) {
            this.subjectId = safe(subjectId);
            this.subjectName = safe(subjectName);
            this.subjectNameEn = safe(subjectNameEn);
            this.periodCount = Math.max(0, periodCount);
            this.targetHtml = safe(targetHtml);
            this.imageUrl = resolveSkillsAssetUrl(imageUrl);
            this.enrolled = enrolled;
        }

        public String displayName(boolean vi) {
            if (!vi && !subjectNameEn.isEmpty()) {
                return subjectNameEn;
            }
            if (!subjectName.isEmpty()) {
                return subjectName;
            }
            return subjectNameEn;
        }
    }

    public static final class SkillsCourse {
        public final String courseId;
        public final String courseName;
        public final String subjectId;
        public final String subjectName;
        public final String groupId;
        public final String semester;
        public final String academicYear;
        public final String term;
        public final String startDate;
        public final String endDate;
        public final String endOnlineTime;
        public final String descriptionHtml;
        public final String imageUrl;

        public SkillsCourse(
                String courseId,
                String courseName,
                String subjectId,
                String subjectName,
                String groupId,
                String semester,
                String academicYear,
                String term,
                String startDate,
                String endDate,
                String endOnlineTime,
                String descriptionHtml,
                String imageUrl
        ) {
            this.courseId = safe(courseId);
            this.courseName = safe(courseName);
            this.subjectId = safe(subjectId);
            this.subjectName = safe(subjectName);
            this.groupId = safe(groupId);
            this.semester = safe(semester);
            this.academicYear = safe(academicYear);
            this.term = safe(term);
            this.startDate = safe(startDate);
            this.endDate = safe(endDate);
            this.endOnlineTime = safe(endOnlineTime);
            this.descriptionHtml = safe(descriptionHtml);
            this.imageUrl = resolveSkillsAssetUrl(imageUrl);
        }
    }

    public static final class SkillsLesson {
        public final long id;
        public final String courseId;
        public final String lessonName;
        public final String descriptionHtml;
        public final String startDate;
        public final String endDate;

        public SkillsLesson(
                long id,
                String courseId,
                String lessonName,
                String descriptionHtml,
                String startDate,
                String endDate
        ) {
            this.id = id;
            this.courseId = safe(courseId);
            this.lessonName = safe(lessonName);
            this.descriptionHtml = safe(descriptionHtml);
            this.startDate = safe(startDate);
            this.endDate = safe(endDate);
        }
    }

    public static final class SkillsUnit {
        public final long id;
        public final long lessonId;
        public final String unitName;
        public final String contentHtml;
        public final String imageUrl;
        public final String fileType;
        public final String filePath;
        public final String fileName;
        public final String fileUrl;
        public final String linkVideo;
        public final String externalLink;
        public final int timeOut;
        public final String studyStatus;
        public final long surveyId;

        public SkillsUnit(
                long id,
                long lessonId,
                String unitName,
                String contentHtml,
                String imageUrl,
                String fileType,
                String filePath,
                String fileName,
                String fileUrl,
                String linkVideo,
                String externalLink,
                int timeOut,
                String studyStatus,
                long surveyId
        ) {
            this.id = id;
            this.lessonId = lessonId;
            this.unitName = safe(unitName);
            this.contentHtml = safe(contentHtml);
            this.imageUrl = resolveSkillsAssetUrl(imageUrl);
            this.fileType = safe(fileType);
            this.filePath = safe(filePath);
            this.fileName = safe(fileName);
            String resolvedFileUrl = resolveSkillsAssetUrl(fileUrl);
            if (resolvedFileUrl.isEmpty() && !this.filePath.isEmpty()) {
                resolvedFileUrl = resolveSkillsAssetUrl(this.filePath);
            }
            this.fileUrl = resolvedFileUrl;
            this.linkVideo = sanitizeHttpsUrl(linkVideo);
            this.externalLink = sanitizeHttpsUrl(externalLink);
            this.timeOut = Math.max(0, timeOut);
            this.studyStatus = safe(studyStatus);
            this.surveyId = surveyId;
        }
    }

    public static final class SkillsResult {
        public final String practiceResult;
        public final String onlineResult;
        public final String attendanceResult;
        public final String overallResult;
        public final String note;

        public SkillsResult(
                String practiceResult,
                String onlineResult,
                String attendanceResult,
                String overallResult,
                String note
        ) {
            this.practiceResult = safe(practiceResult);
            this.onlineResult = safe(onlineResult);
            this.attendanceResult = safe(attendanceResult);
            this.overallResult = safe(overallResult);
            this.note = safe(note);
        }
    }

    public static final class SkillsAttendance {
        public final long id;
        public final String courseId;
        public final String courseName;
        public final String groupId;
        public final String semester;
        public final String dateStr;
        public final String status;

        public SkillsAttendance(
                long id,
                String courseId,
                String courseName,
                String groupId,
                String semester,
                String dateStr,
                String status
        ) {
            this.id = id;
            this.courseId = safe(courseId);
            this.courseName = safe(courseName);
            this.groupId = safe(groupId);
            this.semester = safe(semester);
            this.dateStr = safe(dateStr);
            this.status = safe(status);
        }
    }

    public static final class SkillsSubmission {
        public final long id;
        public final String courseId;
        public final String submissionName;
        public final String descriptionHtml;
        public final String startTime;
        public final String endTime;
        public final boolean visible;
        public final boolean allowLate;
        public final String submissionType;
        public final String uploadedFiles;

        public SkillsSubmission(
                long id,
                String courseId,
                String submissionName,
                String descriptionHtml,
                String startTime,
                String endTime,
                boolean visible,
                boolean allowLate,
                String submissionType,
                String uploadedFiles
        ) {
            this.id = id;
            this.courseId = safe(courseId);
            this.submissionName = safe(submissionName);
            this.descriptionHtml = safe(descriptionHtml);
            this.startTime = safe(startTime);
            this.endTime = safe(endTime);
            this.visible = visible;
            this.allowLate = allowLate;
            this.submissionType = safe(submissionType);
            this.uploadedFiles = safe(uploadedFiles);
        }
    }

    public static final class SkillsDocument {
        public final long id;
        public final String name;
        public final String fileName;
        public final String fileUrl;
        public final String category;

        public SkillsDocument(
                long id,
                String name,
                String fileName,
                String fileUrl,
                String category
        ) {
            this.id = id;
            this.name = safe(name);
            this.fileName = safe(fileName);
            this.fileUrl = resolveSkillsAssetUrl(fileUrl);
            this.category = safe(category);
        }
    }

    public static final class SkillsGroupMember {
        public final long id;
        public final String studentId;
        public final String studentName;
        public final String groupName;
        public final boolean leader;

        public SkillsGroupMember(
                long id,
                String studentId,
                String studentName,
                String groupName,
                boolean leader
        ) {
            this.id = id;
            this.studentId = safe(studentId);
            this.studentName = safe(studentName);
            this.groupName = safe(groupName);
            this.leader = leader;
        }
    }

    // -------------------------------------------------------------------------
    // URL Normalization & Payload Stripping
    // -------------------------------------------------------------------------

    /**
     * Normalizes server-returned relative/Windows paths (e.g. {@code images\homepage\L00019.png},
     * {@code wwwroot\Uploads\Sample\a b.pptx}) or already-absolute HTTPS URLs into safe,
     * percent-encoded HTTPS URLs. Rejects traversal segments, control characters, and non-HTTPS
     * schemes.
     */
    public static String resolveSkillsAssetUrl(String rawPath) {
        if (rawPath == null) {
            return "";
        }
        String trimmed = rawPath.trim();
        if (trimmed.isEmpty() || "null".equalsIgnoreCase(trimmed) || hasControlChars(trimmed)) {
            return "";
        }

        // Check for explicit URL scheme before any path separator.
        int colonIdx = trimmed.indexOf(':');
        if (colonIdx >= 0) {
            int firstSlash = trimmed.indexOf('/');
            int firstBackslash = trimmed.indexOf('\\');
            int firstSep = firstSlash < 0 ? firstBackslash
                    : (firstBackslash < 0 ? firstSlash : Math.min(firstSlash, firstBackslash));
            if (firstSep < 0 || colonIdx < firstSep) {
                return sanitizeHttpsUrl(trimmed);
            }
        }

        // Relative path: normalize Windows backslashes and strip leading slashes / wwwroot/.
        String path = trimmed.replace('\\', '/');
        while (path.startsWith("/")) {
            path = path.substring(1);
        }
        while (path.length() >= 8 && path.regionMatches(true, 0, "wwwroot/", 0, 8)) {
            path = path.substring(8);
            while (path.startsWith("/")) {
                path = path.substring(1);
            }
        }
        if (path.isEmpty()) {
            return "";
        }

        String encodedPath = encodeSafePath(path);
        if (encodedPath.isEmpty()) {
            return "";
        }
        return SKILLS_BASE_URL + "/" + encodedPath;
    }

    /**
     * Validates an absolute HTTPS URL (rejects {@code http:}, {@code javascript:}, {@code file:},
     * {@code data:}, {@code content:}, userinfo, control chars, and traversal segments).
     */
    private static String sanitizeHttpsUrl(String rawUrl) {
        if (rawUrl == null) {
            return "";
        }
        String trimmed = rawUrl.trim();
        if (trimmed.length() < 9 || hasControlChars(trimmed)) {
            return "";
        }
        if (!trimmed.regionMatches(true, 0, "https://", 0, 8)) {
            return "";
        }
        String rest = trimmed.substring(8);
        int pathStart = indexOfAny(rest, '/', '?', '#');
        String authority = pathStart >= 0 ? rest.substring(0, pathStart) : rest;
        String tail = pathStart >= 0 ? rest.substring(pathStart) : "";

        if (authority.isEmpty() || authority.indexOf('@') >= 0 || authority.indexOf('\\') >= 0
                || hasWhitespace(authority)) {
            return "";
        }

        if (tail.isEmpty()) {
            return "https://" + authority;
        }

        // Separate path, query, and fragment.
        int qIdx = tail.indexOf('?');
        int hIdx = tail.indexOf('#');
        int pathEnd = tail.length();
        if (qIdx >= 0 && qIdx < pathEnd) {
            pathEnd = qIdx;
        }
        if (hIdx >= 0 && hIdx < pathEnd) {
            pathEnd = hIdx;
        }
        String rawPath = tail.substring(0, pathEnd);
        String suffix = tail.substring(pathEnd);

        String normalizedPath = rawPath.replace('\\', '/');
        String encodedPath;
        if (normalizedPath.isEmpty() || "/".equals(normalizedPath)) {
            encodedPath = normalizedPath;
        } else {
            String withoutLeading = normalizedPath.startsWith("/") ? normalizedPath.substring(1) : normalizedPath;
            if (withoutLeading.isEmpty()) {
                encodedPath = "/";
            } else {
                String segs = encodeSafePath(withoutLeading);
                if (segs.isEmpty()) {
                    return "";
                }
                encodedPath = "/" + segs;
            }
        }
        String safeSuffix = suffix.replace(" ", "%20");
        return "https://" + authority + encodedPath + safeSuffix;
    }

    private static String encodeSafePath(String relativePath) {
        String[] parts = relativePath.split("/", -1);
        StringBuilder sb = new StringBuilder(relativePath.length() + 16);
        for (String rawSeg : parts) {
            if (rawSeg.isEmpty() || ".".equals(rawSeg)) {
                continue;
            }
            if ("..".equals(rawSeg)) {
                return "";
            }
            String decoded = decodePercentEscapes(rawSeg);
            if ("..".equals(decoded) || ".".equals(decoded)
                    || decoded.indexOf('/') >= 0 || decoded.indexOf('\\') >= 0
                    || decoded.indexOf('\0') >= 0 || hasControlChars(decoded)) {
                return "";
            }
            if (sb.length() > 0) {
                sb.append('/');
            }
            sb.append(encodePathSegment(decoded));
        }
        return sb.toString();
    }

    private static String decodePercentEscapes(String segment) {
        if (segment.indexOf('%') < 0) {
            return segment;
        }
        int len = segment.length();
        byte[] buf = new byte[len];
        int out = 0;
        for (int i = 0; i < len; i++) {
            char c = segment.charAt(i);
            if (c == '%' && i + 2 < len) {
                int hi = hexDigit(segment.charAt(i + 1));
                int lo = hexDigit(segment.charAt(i + 2));
                if (hi >= 0 && lo >= 0) {
                    buf[out++] = (byte) ((hi << 4) | lo);
                    i += 2;
                    continue;
                }
            }
            if (c < 0x80) {
                buf[out++] = (byte) c;
            } else {
                byte[] utf8 = String.valueOf(c).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if (out + utf8.length > buf.length) {
                    byte[] grown = new byte[Math.max(buf.length * 2, out + utf8.length)];
                    System.arraycopy(buf, 0, grown, 0, out);
                    buf = grown;
                }
                System.arraycopy(utf8, 0, buf, out, utf8.length);
                out += utf8.length;
            }
        }
        return new String(buf, 0, out, java.nio.charset.StandardCharsets.UTF_8);
    }

    private static String encodePathSegment(String segment) {
        try {
            return URLEncoder.encode(segment, "UTF-8")
                    .replace("+", "%20")
                    .replace("%21", "!")
                    .replace("%27", "'")
                    .replace("%28", "(")
                    .replace("%29", ")")
                    .replace("%7E", "~");
        } catch (Throwable ignored) {
            return segment.replace(" ", "%20");
        }
    }

    private static int hexDigit(char c) {
        if (c >= '0' && c <= '9') {
            return c - '0';
        }
        if (c >= 'a' && c <= 'f') {
            return c - 'a' + 10;
        }
        if (c >= 'A' && c <= 'F') {
            return c - 'A' + 10;
        }
        return -1;
    }

    private static boolean hasControlChars(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c <= 0x1F || c == 0x7F) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasWhitespace(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (Character.isWhitespace(s.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    private static int indexOfAny(String s, char a, char b, char c) {
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == a || ch == b || ch == c) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Strips giant embedded Base64 image fields ({@code ImageCourse}, {@code ImageCourseJson},
     * {@code Base64Image}, case-insensitive) from Skills LMS course responses before caching in
     * memory or on disk. Preserves all other metadata such as {@code CourseID}, {@code CourseName},
     * and {@code LinkImage}.
     */
    public static String stripEmbeddedCourseBase64(String rawJson) {
        if (rawJson == null) {
            return "";
        }
        String trimmed = rawJson.trim();
        if (trimmed.isEmpty()) {
            return rawJson;
        }
        try {
            if (trimmed.startsWith("{")) {
                JSONObject root = new JSONObject(trimmed);
                stripObjectRecursive(root, 0);
                return root.toString();
            }
            if (trimmed.startsWith("[")) {
                JSONArray root = new JSONArray(trimmed);
                stripArrayRecursive(root, 0);
                return root.toString();
            }
        } catch (Throwable ignored) {
            return rawJson;
        }
        return rawJson;
    }

    private static void stripObjectRecursive(JSONObject obj, int depth) {
        if (obj == null || depth > BASE64_STRIP_MAX_DEPTH) {
            return;
        }
        List<String> keysToClear = null;
        List<Object> children = null;
        Iterator<String> it = obj.keys();
        while (it.hasNext()) {
            String key = it.next();
            if (key == null) {
                continue;
            }
            if (BASE64_IMAGE_KEYS.contains(key.toLowerCase(Locale.US))) {
                if (keysToClear == null) {
                    keysToClear = new ArrayList<>(4);
                }
                keysToClear.add(key);
            } else if (depth < BASE64_STRIP_MAX_DEPTH) {
                Object val = obj.opt(key);
                if (val instanceof JSONObject || val instanceof JSONArray) {
                    if (children == null) {
                        children = new ArrayList<>(4);
                    }
                    children.add(val);
                }
            }
        }
        if (keysToClear != null) {
            for (String k : keysToClear) {
                try {
                    obj.put(k, "");
                } catch (Throwable ignored) {
                }
            }
        }
        if (children != null) {
            for (Object child : children) {
                if (child instanceof JSONObject) {
                    stripObjectRecursive((JSONObject) child, depth + 1);
                } else if (child instanceof JSONArray) {
                    stripArrayRecursive((JSONArray) child, depth + 1);
                }
            }
        }
    }

    private static void stripArrayRecursive(JSONArray arr, int depth) {
        if (arr == null || depth > BASE64_STRIP_MAX_DEPTH) {
            return;
        }
        for (int i = 0; i < arr.length(); i++) {
            Object val = arr.opt(i);
            if (val instanceof JSONObject) {
                stripObjectRecursive((JSONObject) val, depth + 1);
            } else if (val instanceof JSONArray) {
                stripArrayRecursive((JSONArray) val, depth + 1);
            }
        }
    }

    // -------------------------------------------------------------------------
    // Defensive JSON Parsers (15)
    // -------------------------------------------------------------------------

    public static List<SkillsAnnouncement> parseAnnouncements(String rawJson) {
        JSONArray arr = optRootArray(rawJson, "lstNew");
        if (arr == null || arr.length() == 0) {
            return Collections.emptyList();
        }
        List<SkillsAnnouncement> out = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            out.add(new SkillsAnnouncement(
                    optLong(o, "ID"),
                    optStr(o, "Title"),
                    optStr(o, "ContentPost"),
                    optStr(o, "strPostDateTime"),
                    optStr(o, "CourseIDs"),
                    optStr(o, "Semester"),
                    optStr(o, "AcademicYear"),
                    optStr(o, "Term")
            ));
        }
        return out.isEmpty() ? Collections.<SkillsAnnouncement>emptyList() : Collections.unmodifiableList(out);
    }

    public static List<SkillsSubject> parseSubjects(String rawJson) {
        JSONArray arr = optRootArray(rawJson, "lstSubject");
        if (arr == null || arr.length() == 0) {
            return Collections.emptyList();
        }
        List<SkillsSubject> out = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            out.add(new SkillsSubject(
                    optStr(o, "SubjectID"),
                    optStr(o, "SubjectName"),
                    optStr(o, "SubjectNameEN"),
                    optInt(o, "PeriodCount"),
                    optStr(o, "Target"),
                    optStr(o, "LinkImageUrl"),
                    optBool(o, "IsEnroll")
            ));
        }
        return out.isEmpty() ? Collections.<SkillsSubject>emptyList() : Collections.unmodifiableList(out);
    }

    public static List<SkillsCourse> parseMyCourses(String rawJson) {
        JSONArray arr = optRootArray(rawJson, "listCourse");
        if (arr == null || arr.length() == 0) {
            return Collections.emptyList();
        }
        List<SkillsCourse> out = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            out.add(parseCourseObject(o));
        }
        return out.isEmpty() ? Collections.<SkillsCourse>emptyList() : Collections.unmodifiableList(out);
    }

    public static SkillsCourse parseCourseDetail(String rawJson) {
        JSONObject root = optRootObject(rawJson);
        if (root == null) {
            return null;
        }
        JSONObject courseObj = root.optJSONObject("course");
        if (courseObj == null) {
            return null;
        }
        SkillsCourse course = parseCourseObject(courseObj);
        return course.courseId.isEmpty() && course.courseName.isEmpty() ? null : course;
    }

    private static SkillsCourse parseCourseObject(JSONObject o) {
        return new SkillsCourse(
                optStr(o, "CourseID"),
                optStr(o, "CourseName"),
                optStr(o, "SubjectID"),
                optStr(o, "SubjectName"),
                optStr(o, "GroupID"),
                optStr(o, "Semester"),
                optStr(o, "NamHoc"),
                optStr(o, "HocKy"),
                optStr(o, "StartDate"),
                optStr(o, "EndDate"),
                optStr(o, "EndOnlineTime"),
                optStr(o, "Description"),
                optStr(o, "LinkImage")
        );
    }

    public static String parseCourseRulesHtml(String rawJson) {
        JSONObject root = optRootObject(rawJson);
        return root != null ? optStr(root, "quyDinh") : "";
    }

    public static List<SkillsResult> parseResults(String rawJson) {
        JSONArray arr = optRootArray(rawJson, "listKetQuaHocTap");
        if (arr == null || arr.length() == 0) {
            return Collections.emptyList();
        }
        List<SkillsResult> out = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            out.add(new SkillsResult(
                    optStr(o, "KetQuaThucHanh"),
                    optStr(o, "KetQuaHocOnline"),
                    optStr(o, "KetQuaDiemDanh"),
                    optStr(o, "KetQuaMonHoc"),
                    optStr(o, "GhiChu")
            ));
        }
        return out.isEmpty() ? Collections.<SkillsResult>emptyList() : Collections.unmodifiableList(out);
    }

    public static List<SkillsAttendance> parseAttendance(String rawJson) {
        JSONArray arr = optRootArray(rawJson, "lstAttendance");
        if (arr == null || arr.length() == 0) {
            return Collections.emptyList();
        }
        List<SkillsAttendance> out = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            String dateStr = optStr(o, "AttendentDateStr");
            if (dateStr.isEmpty()) {
                dateStr = optStr(o, "strAttendentDate");
            }
            out.add(new SkillsAttendance(
                    optLong(o, "ID"),
                    optStr(o, "CourseID"),
                    optStr(o, "CourseName"),
                    optStr(o, "GroupID"),
                    optStr(o, "Semester"),
                    dateStr,
                    optStr(o, "LearningStatus")
            ));
        }
        return out.isEmpty() ? Collections.<SkillsAttendance>emptyList() : Collections.unmodifiableList(out);
    }

    public static List<SkillsSubmission> parseSubmissions(String rawJson) {
        JSONArray arr = optRootArray(rawJson, "courseSubmission");
        if (arr == null || arr.length() == 0) {
            return Collections.emptyList();
        }
        List<SkillsSubmission> out = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            out.add(new SkillsSubmission(
                    optLong(o, "ID"),
                    optStr(o, "CourseID"),
                    optStr(o, "SubmissionName"),
                    optStr(o, "Description"),
                    optStr(o, "StartTimeSubmission"),
                    optStr(o, "EndTimeSubmission"),
                    optBool(o, "IsShow"),
                    optBool(o, "IsAllowSubmitLate"),
                    optStr(o, "SubmissionType"),
                    formatUploadedFiles(o, "ListFileUpload")
            ));
        }
        return out.isEmpty() ? Collections.<SkillsSubmission>emptyList() : Collections.unmodifiableList(out);
    }

    public static List<SkillsDocument> parseSampleReports(String rawJson) {
        JSONArray arr = optRootArray(rawJson, "lstSampleReportDocument");
        if (arr == null || arr.length() == 0) {
            return Collections.emptyList();
        }
        List<SkillsDocument> out = new ArrayList<>(arr.length());
        appendDocuments(out, arr, "sample");
        return out.isEmpty() ? Collections.<SkillsDocument>emptyList() : Collections.unmodifiableList(out);
    }

    public static List<SkillsDocument> parseReferenceDocs(String rawJson) {
        JSONArray arr = optRootArray(rawJson, "lstReferenceDocument");
        if (arr == null || arr.length() == 0) {
            return Collections.emptyList();
        }
        List<SkillsDocument> out = new ArrayList<>(arr.length());
        appendDocuments(out, arr, "ref");
        return out.isEmpty() ? Collections.<SkillsDocument>emptyList() : Collections.unmodifiableList(out);
    }

    public static List<SkillsGroupMember> parseGroupRoster(String rawJson) {
        JSONArray arr = optRootArray(rawJson, "lstCourseStudentGroupDetail");
        if (arr == null || arr.length() == 0) {
            return Collections.emptyList();
        }
        List<SkillsGroupMember> out = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            out.add(new SkillsGroupMember(
                    optLong(o, "ID"),
                    optStr(o, "StudentID"),
                    optStr(o, "StudentName"),
                    optStr(o, "GroupName"),
                    optBool(o, "GroupLeader")
            ));
        }
        return out.isEmpty() ? Collections.<SkillsGroupMember>emptyList() : Collections.unmodifiableList(out);
    }

    public static List<SkillsLesson> parseLessons(String rawJson) {
        JSONArray arr = optRootArray(rawJson, "lstLesson");
        if (arr == null || arr.length() == 0) {
            return Collections.emptyList();
        }
        List<SkillsLesson> out = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            out.add(new SkillsLesson(
                    optLong(o, "ID"),
                    optStr(o, "CourseID"),
                    optStr(o, "LessonName"),
                    optStr(o, "Description"),
                    optStr(o, "StartDate"),
                    optStr(o, "EndDate")
            ));
        }
        return out.isEmpty() ? Collections.<SkillsLesson>emptyList() : Collections.unmodifiableList(out);
    }

    public static List<SkillsUnit> parseUnits(String rawJson) {
        JSONArray arr = optRootArray(rawJson, "lstUnit");
        if (arr == null || arr.length() == 0) {
            return Collections.emptyList();
        }
        List<SkillsUnit> out = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            out.add(new SkillsUnit(
                    optLong(o, "ID"),
                    optLong(o, "LessonID"),
                    optStr(o, "UnitName"),
                    optStr(o, "Content"),
                    optStr(o, "URLImage"),
                    optStr(o, "FileType"),
                    optStr(o, "FilePath"),
                    optStr(o, "FileName"),
                    optStr(o, "FileUrl"),
                    optStr(o, "LinkVideo"),
                    optStr(o, "Link"),
                    optInt(o, "TimeOut"),
                    optStr(o, "StudyStatus"),
                    optLong(o, "SurveyID")
            ));
        }
        return out.isEmpty() ? Collections.<SkillsUnit>emptyList() : Collections.unmodifiableList(out);
    }

    public static List<SkillsDocument> parseLessonFiles(String rawJson) {
        JSONObject root = optRootObject(rawJson);
        if (root == null) {
            return Collections.emptyList();
        }
        List<SkillsDocument> out = new ArrayList<>();
        appendDocuments(out, root.optJSONArray("lstFileHocLieu"), "hoclieu");
        appendDocuments(out, root.optJSONArray("lstFileTaiLieuThamKhao"), "ref");
        return out.isEmpty() ? Collections.<SkillsDocument>emptyList() : Collections.unmodifiableList(out);
    }

    public static String parseOpenCourseId(String rawJson) {
        JSONObject root = optRootObject(rawJson);
        return root != null ? optStr(root, "courseID") : "";
    }

    // -------------------------------------------------------------------------
    // Internal JSON Helpers
    // -------------------------------------------------------------------------

    private static void appendDocuments(List<SkillsDocument> out, JSONArray arr, String category) {
        if (arr == null || arr.length() == 0) {
            return;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            String name = firstOptStr(o, "DocumentName", "Title", "Name");
            String fileName = optStr(o, "FileName");
            String filePath = firstOptStr(o, "FilePath", "FileUrl", "Link");
            out.add(new SkillsDocument(
                    optLong(o, "ID"),
                    name,
                    fileName,
                    filePath,
                    category
            ));
        }
    }

    private static JSONObject optRootObject(String rawJson) {
        if (rawJson == null) {
            return null;
        }
        String trimmed = rawJson.trim();
        if (!trimmed.startsWith("{")) {
            return null;
        }
        try {
            return new JSONObject(trimmed);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static JSONArray optRootArray(String rawJson, String key) {
        JSONObject root = optRootObject(rawJson);
        if (root == null || key == null) {
            return null;
        }
        JSONArray arr = root.optJSONArray(key);
        return arr != null ? arr : null;
    }

    private static String optStr(JSONObject o, String key) {
        if (o == null || key == null || !o.has(key) || o.isNull(key)) {
            return "";
        }
        Object raw = o.opt(key);
        if (raw == null || raw == JSONObject.NULL) {
            return "";
        }
        String s = String.valueOf(raw).trim();
        return "null".equalsIgnoreCase(s) ? "" : s;
    }

    private static String firstOptStr(JSONObject o, String... keys) {
        if (o == null || keys == null) {
            return "";
        }
        for (String key : keys) {
            String v = optStr(o, key);
            if (!v.isEmpty()) {
                return v;
            }
        }
        return "";
    }

    private static String formatUploadedFiles(JSONObject o, String key) {
        if (o == null || key == null || !o.has(key) || o.isNull(key)) {
            return "";
        }
        Object raw = o.opt(key);
        if (raw == null || raw == JSONObject.NULL) {
            return "";
        }
        if (raw instanceof JSONArray) {
            JSONArray arr = (JSONArray) raw;
            if (arr.length() == 0) {
                return "";
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < arr.length(); i++) {
                Object item = arr.opt(i);
                String piece = "";
                if (item instanceof JSONObject) {
                    piece = firstOptStr((JSONObject) item, "FileName", "Name", "FilePath");
                } else if (item != null && item != JSONObject.NULL) {
                    piece = String.valueOf(item).trim();
                }
                if (!piece.isEmpty() && !"null".equalsIgnoreCase(piece)) {
                    if (sb.length() > 0) {
                        sb.append(", ");
                    }
                    sb.append(piece);
                }
            }
            return sb.toString();
        }
        return optStr(o, key);
    }

    private static int optInt(JSONObject o, String key) {
        if (o == null || key == null || !o.has(key) || o.isNull(key)) {
            return 0;
        }
        Object raw = o.opt(key);
        if (raw instanceof Number) {
            return ((Number) raw).intValue();
        }
        if (raw instanceof String) {
            try {
                return Integer.parseInt(((String) raw).trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return 0;
    }

    private static long optLong(JSONObject o, String key) {
        if (o == null || key == null || !o.has(key) || o.isNull(key)) {
            return 0L;
        }
        Object raw = o.opt(key);
        if (raw instanceof Number) {
            return ((Number) raw).longValue();
        }
        if (raw instanceof String) {
            try {
                return Long.parseLong(((String) raw).trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return 0L;
    }

    private static boolean optBool(JSONObject o, String key) {
        if (o == null || key == null || !o.has(key) || o.isNull(key)) {
            return false;
        }
        Object raw = o.opt(key);
        if (raw instanceof Boolean) {
            return (Boolean) raw;
        }
        if (raw instanceof Number) {
            return ((Number) raw).intValue() != 0;
        }
        if (raw instanceof String) {
            String s = ((String) raw).trim().toLowerCase(Locale.US);
            return "true".equals(s) || "1".equals(s) || "yes".equals(s);
        }
        return false;
    }

    private static String safe(String s) {
        return s != null ? s.trim() : "";
    }
}
