package com.lixin.capability.digiwin.e10;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Test-only, fail-closed diagnostics. No network, files, raw response, message or cause output. */
final class E10OapiLiveDiagnostics {
    static final int MAX_DESCRIPTION_INPUT = 1024;
    static final int MAX_DESCRIPTION_OUTPUT = 96;
    private static final Pattern CONTROLS = Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Cs}\\p{Zl}\\p{Zp}]");
    private static final Pattern URL = Pattern.compile("(?i)(?:https?|ftp)://\\S+");
    private static final Pattern IP = Pattern.compile("(?:\\b\\d{1,3}(?:\\.\\d{1,3}){3}\\b|\\[[0-9a-fA-F:]+\\])");
    private static final Pattern CREDENTIAL = Pattern.compile(
            "(?iu)(?:token|key|secret|password|passwd|authorization|bearer|账号|账套)\\s*[:=：]?\\s*[^\\s,;]+"
    );
    private final boolean enabled;
    private final List<String> identities = new ArrayList<>();

    private E10OapiLiveDiagnostics(Map<String, String> env) {
        enabled = enabled(env);
        for (String key : new String[]{"E10_IT_ENDPOINT", "E10_IT_HOST_VER", "E10_IT_HOST_PROD",
                "E10_IT_HOST_TIMEZONE", "E10_IT_HOST_IP", "E10_IT_HOST_ID", "E10_IT_HOST_LANG",
                "E10_IT_HOST_ACCT", "E10_IT_SERVICE_PROD", "E10_IT_SERVICE_IP", "E10_IT_SERVICE_ID"}) {
            String value = env.get(key);
            if (value != null && !value.isEmpty() && value.length() <= MAX_DESCRIPTION_INPUT) identities.add(value);
        }
    }

    static boolean enabled(Map<String, String> env) {
        return "true".equals(env.get("E10_IT_ENABLED")) && "true".equals(env.get("E10_IT_DIAGNOSTICS"));
    }

    static String failure(E10Exception failure, long elapsedMs, Map<String, String> env) {
        return new E10OapiLiveDiagnostics(env).format(failure.getResponse(), failure, elapsedMs);
    }

    static String success(E10Response response, long elapsedMs, Map<String, String> env) {
        return new E10OapiLiveDiagnostics(env).format(response, null, elapsedMs);
    }

    private String format(E10Response response, E10Exception failure, long elapsedMs) {
        E10Execution execution = response == null ? null : response.getExecution();
        Integer httpStatus = failure == null ? Integer.valueOf(response.getHttpStatus()) : failure.getHttpStatus();
        return "E10_LIVE_DIAGNOSTIC http=" + httpStatus
                + " elapsedMs=" + Math.max(0, elapsedMs)
                + " reason=" + (failure == null ? "NONE" : failure.getReason())
                + " outcome=" + (failure == null ? E10Exception.Outcome.RESPONSE_RECEIVED : failure.getOutcome())
                + " executionCode=" + code(execution == null ? null : execution.getCode())
                + " sqlCode=" + code(execution == null ? null : execution.getSqlCode())
                + " description=" + description(execution == null ? null : execution.getDescription())
                + " indicators=" + indicators(execution == null ? null : execution.getDescription())
                + " executionStatus=" + (response == null ? "UNAVAILABLE" : response.getExecutionStatus())
                + " itemStatus=" + (response == null ? "UNAVAILABLE" : response.getItemStatus())
                + " tokenIdPresent=" + (execution != null && execution.getTokenId() != null);
    }

    private String code(String value) {
        if (identities.contains(value)) return "WITHHELD";
        return safeCode(value);
    }

    static String safeCode(String value) {
        if (value == null) return "MISSING";
        if (value.isEmpty()) return "EMPTY";
        return value.matches("-?[0-9]{1,12}") ? value : "WITHHELD";
    }

    private String indicators(String value) {
        if (!enabled) return "WITHHELD";
        if (value == null || value.length() > MAX_DESCRIPTION_INPUT) return "UNAVAILABLE";
        String clean = CONTROLS.matcher(value).replaceAll(" ");
        for (String identity : identities) {
            clean = Pattern.compile(Pattern.quote(identity), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
                    .matcher(clean).replaceAll(" ");
        }
        // Only fixed labels are emitted. Keep credential *words* as indicators, never their values.
        clean = IP.matcher(URL.matcher(clean).replaceAll(" ")).replaceAll(" ").toLowerCase(Locale.ROOT);
        String[][] dictionary = {
                {"ACCOUNT", "账号", "帐号", "账套", "帐套", "account", "使用者"},
                {"LOGIN", "登录", "登入", "login", "logon"},
                {"PERMISSION", "权限", "權限", "permission", "授权", "授權", "authentication"},
                {"NOT_FOUND", "不存在", "找不到", "未找到", "not found", "does not exist"},
                {"SERVICE", "服务", "服務", "接口", "介面", "service"},
                {"SIGNATURE", "md5", "签名", "簽名", "signature", "摘要"},
                {"TIMESTAMP", "时间戳", "時戳", "timestamp"},
                {"PARAMETER", "参数", "參數", "parameter", "argument"},
                {"REQUIRED", "必填", "不能为空", "不能為空", "required", "missing"},
                {"JSON", "json", "反序列化", "deserialize"},
                {"RUNTIME", "exception", "异常", "異常", "内部错误", "內部錯誤"},
                {"LICENSE", "license", "licence", "许可", "授權碼"},
                {"QUERY_PROJECT_ID", "queryprojectid"},
                {"PAGE_SIZE", "pagesize", "page_size"},
                {"PAGE_NO", "pageno", "page_no"}
        };
        StringBuilder result = new StringBuilder();
        for (String[] entry : dictionary) {
            for (int i = 1; i < entry.length; i++) {
                if (clean.contains(entry[i])) {
                    if (result.length() != 0) result.append(',');
                    result.append(entry[0]);
                    break;
                }
            }
        }
        return result.length() == 0 ? "NONE" : result.toString();
    }

    private String description(String value) {
        if ("执行成功".equals(value)) return "SUCCESS_TEXT";
        if (!enabled) return "WITHHELD";
        if (value == null) return "MISSING";
        if (value.isEmpty()) return "EMPTY";
        // Never truncate and then print an unreviewed prefix. Oversize input is entirely withheld.
        if (value.length() > MAX_DESCRIPTION_INPUT) return "WITHHELD_OVERSIZE";
        String clean = CONTROLS.matcher(value).replaceAll(" ");
        // Known values first, before separators could split a configured identity.
        for (String identity : identities) {
            clean = Pattern.compile(Pattern.quote(identity), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
                    .matcher(clean).replaceAll("[REDACTED]");
        }
        clean = URL.matcher(clean).replaceAll("[REDACTED_URL]");
        clean = IP.matcher(clean).replaceAll("[REDACTED_IP]");
        clean = CREDENTIAL.matcher(clean).replaceAll("[REDACTED_CREDENTIAL]");
        // A regex blacklist cannot reliably remove unknown people/documents or obfuscated credentials.
        // Only fixed, bounded summaries ever leave this method; no substring of remote text is emitted.
        if (clean.contains("{") || clean.contains("}") || clean.contains("HTTP/")) return "WITHHELD_STRUCTURED";
        String lower = clean.toLowerCase(Locale.ROOT);
        if (clean.contains("查询参数不合法") || lower.contains("invalid query parameter"))
            return "SUMMARY_PARAMETER_REJECTION_MENTION";
        if (clean.contains("接口访问权限不足") || lower.contains("permission denied"))
            return "SUMMARY_PERMISSION_REJECTION_MENTION";
        if (clean.contains("签名校验失败") || lower.contains("invalid signature"))
            return "SUMMARY_SIGNATURE_REJECTION_MENTION";
        if (clean.contains("时间戳无效") || lower.contains("invalid timestamp"))
            return "SUMMARY_TIMESTAMP_REJECTION_MENTION";
        if (clean.contains("服务不存在") || lower.contains("service not found"))
            return "SUMMARY_SERVICE_NOT_FOUND_MENTION";
        if (clean.contains("内部执行错误") || lower.contains("internal execution error"))
            return "SUMMARY_INTERNAL_ERROR_MENTION";
        return "WITHHELD_UNCLASSIFIED";
    }
}
