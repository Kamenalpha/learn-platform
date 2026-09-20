package com.rag.edu.common;

import lombok.extern.slf4j.Slf4j;

/**
 * 对外错误文案收敛工具(T1-5)。
 *
 * <p>此前多处业务异常把 {@code e.getMessage()} 直接拼进对用户可见的文案,会把内部细节
 * (服务端点、密钥提示、SQL、文件路径等)暴露在前端。本工具统一约定:</p>
 * <ul>
 *   <li>返回给用户的 message 只保留<b>固定场景文案</b>(不携带任何原始异常文本);</li>
 *   <li>完整异常信息与堆栈改记 {@code log.error},排障能力不下降;</li>
 *   <li>可选的场景上下文字段(如 userId、resourceId)只写入日志,不进入用户文案。</li>
 * </ul>
 *
 * <p>用法:{@code throw new BizException(ErrorText.of("大模型调用失败", e, "userId=" + userId));}</p>
 */
@Slf4j
public final class ErrorText {

    /** 对外统一追加的兜底提示(仍与场景词拼接,保持原有前缀语义)。 */
    private static final String SUFFIX = ",请稍后重试";

    private ErrorText() {
    }

    /**
     * 生成对外错误文案,并把完整异常记入日志。
     *
     * @param scene 场景词(如"大模型调用失败"),会原样出现在用户可见文案中
     * @param e     原始异常/错误(可为 null;取 Throwable 以兼容 Reactor 的 onErrorResume)
     * @param ctx   可选的排障上下文字段(如 userId、resourceId),仅写入日志
     * @return 固定文案 {@code scene + ",请稍后重试"}
     */
    public static String of(String scene, Throwable e, Object... ctx) {
        String detail = e == null ? null : e.getMessage();
        if (ctx == null || ctx.length == 0) {
            log.error("{}: {}", scene, detail, e);
        } else {
            log.error("{} ({}): {}", scene, join(ctx), detail, e);
        }
        return scene + SUFFIX;
    }

    private static String join(Object[] ctx) {
        StringBuilder sb = new StringBuilder();
        for (Object c : ctx) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(c);
        }
        return sb.toString();
    }
}
