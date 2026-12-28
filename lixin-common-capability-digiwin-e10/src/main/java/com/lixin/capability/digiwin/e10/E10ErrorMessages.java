package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.response.E10ObservedRecord;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.regex.Pattern;
import javax.net.ssl.SSLException;
import org.apache.http.impl.EnglishReasonPhraseCatalog;

/** 只提取可展示的错误，禁止回传原始报文、堆栈、地址及任意异常文本。 */
final class E10ErrorMessages {
    private E10ErrorMessages() { }

    private static final Pattern PRIVATE = Pattern.compile(
            "(?is)(?:token(?:_?id)?|password|passwd|secret|authorization|cookie|api[_-]?key|密码|密钥|口令)[\"']?\\s*[:=：]"
            + "|bearer\\s+\\S+|(?:Digiwin|System)\\.\\S+Exception|\\bselect\\s+.+\\s+from\\s+"
            + "|(?:^|[\\r\\n])\\s*(?:at |在 )\\S+\\(|https?://|<[^>]+>");

    static String display(E10Exception e) {
        switch (e.getReason()) {
            case EXECUTION:
            case RESULT_ERROR:
                return business(e.getResponse());
            case CONNECTION:
            case TIMEOUT:
                return connection(e);
            case HTTP_STATUS:
                Integer status = e.getHttpStatus();
                if (status == null) return "ERP HTTP 请求失败";
                String phrase = status >= 100 && status < 600
                        ? EnglishReasonPhraseCatalog.INSTANCE.getReason(status, Locale.ENGLISH) : null;
                return "ERP HTTP " + status + (phrase == null ? "" : " " + phrase);
            case PROTOCOL:
                for (Throwable t = e.getCause(); t != null; t = t.getCause()) {
                    if (t instanceof E10ObservedRecord.FieldTypeError) return t.getMessage();
                }
                return "ERP 响应结构与接口约定不符";
            case JSON_PARSE: return "ERP 返回的内容无法解析为 JSON";
            case CONFIGURATION: return "ERP 客户端配置无效";
            case INVALID_REQUEST: return "ERP 请求参数无效";
            case CLOSED: return "ERP 客户端已关闭";
            default: return "ERP 请求失败";
        }
    }

    private static String business(E10Response response) {
        if (response == null) return "ERP 执行失败";
        StringJoiner messages = new StringJoiner("\n");
        if (response.getExecutionStatus() != E10Response.ExecutionStatus.SUCCESS) {
            add(messages, response.getExecution().getDescription());
        }
        JsonNode errors = response.parameterView().path("result").path("error");
        if (errors.isArray()) {
            for (JsonNode error : errors) {
                if (messages.length() >= 2000) break;
                add(messages, error.path("message").textValue());
            }
        }
        String text = messages.length() == 0 ? "ERP 执行失败" : messages.toString();
        return response.getItemStatus() == E10Response.ItemStatus.PARTIAL_SUCCESS
                ? "ERP 部分成功，请核对原单。\n" + text : text;
    }

    private static void add(StringJoiner messages, String text) {
        if (text == null || text.trim().isEmpty() || PRIVATE.matcher(text).find()) return;
        int remaining = 2000 - messages.length();
        if (remaining > 0) messages.add(text.length() > remaining ? text.substring(0, remaining) + "…" : text);
    }

    private static String connection(E10Exception e) {
        boolean timeout = e.getReason() == E10Exception.Reason.TIMEOUT;
        String summary = timeout ? "ERP 请求超时" : "ERP 服务连接失败";
        for (Throwable t = e.getCause(); t != null; t = t.getCause()) {
            if (t instanceof UnknownHostException) return "ERP 服务地址无法解析";
            if (t instanceof SSLException) return "ERP 服务安全连接失败";
            String message = t.getMessage();
            if (message == null) continue;
            for (String reason : NETWORK_REASONS) {
                if (message.toLowerCase(Locale.ROOT).contains(reason.toLowerCase(Locale.ROOT))) {
                    return summary + "（" + reason + "）";
                }
            }
        }
        return summary;
    }

    private static final String[] NETWORK_REASONS = {
        "Connection refused", "Connection reset", "Read timed out", "Connect timed out",
        "Timeout waiting for connection from pool", "No route to host", "Network is unreachable",
        "Broken pipe", "Connection timed out", "failed to respond"
    };
}
