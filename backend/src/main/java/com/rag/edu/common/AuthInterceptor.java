package com.rag.edu.common;

import com.rag.edu.system.entity.SysUser;
import com.rag.edu.system.mapper.SysUserMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.AsyncHandlerInterceptor;

/**
 * JWT 认证拦截器:
 * - /api/** 全部拦截(登录/注册已排除)
 * - /api/admin/** 额外要求管理员角色
 * - 支持 Authorization: Bearer xxx;token 查询参数仅限预览类接口(/api/docs/{docId}/file 与 /api/public/docs/{resourceId}/preview),
 *   用于浏览器直接打开文件预览链接,避免在其它接口的 URL 中泄露 token
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements AsyncHandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final SysUserMapper userMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        UserContext.clear();
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String token = request.getHeader("Authorization");
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        if (token == null || token.isBlank()) {
            // ?token= 仅用于浏览器直接打开文件预览链接,限定为预览类接口,
            // 避免 token 出现在其他接口的 URL 中(网关日志/浏览器历史),缩小泄露面(代码审查报告 3.1)
            if (isTokenPreviewPath(request.getRequestURI())) {
                token = request.getParameter("token");
            }
        }
        if (token == null || token.isBlank()) {
            throw new BizException(401, "未登录或登录已过期");
        }
        LoginUser user;
        try {
            user = jwtUtil.parse(token);
        } catch (Exception e) {
            throw new BizException(401, "未登录或登录已过期");
        }
        SysUser account = user.getUserId() == null ? null : userMapper.selectById(user.getUserId());
        if (account == null || !Integer.valueOf(1).equals(account.getStatus())
                || !jwtUtil.hasCurrentPassword(token, account.getPassword())) {
            throw new BizException(401, "账号或登录状态已失效,请重新登录");
        }
        user = new LoginUser(account.getUserId(), account.getUsername(), account.getRole());
        if (request.getRequestURI().startsWith("/api/admin") && (user.getRole() == null || user.getRole() != 1)) {
            throw new BizException(403, "无权限,仅管理员可访问");
        }
        UserContext.set(user);
        return true;
    }

    @Override
    public void afterConcurrentHandlingStarted(HttpServletRequest request, HttpServletResponse response, Object handler) {
        UserContext.clear();
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }

    /**
     * 是否允许通过 ?token= 参数鉴权的预览类接口:
     * /api/docs/{docId}/file(文档文件下载) 与 /api/public/docs/{resourceId}/preview(公开资源预览)
     */
    private boolean isTokenPreviewPath(String uri) {
        if (uri == null) {
            return false;
        }
        return (uri.startsWith("/api/docs/") && uri.endsWith("/file"))
                || (uri.startsWith("/api/public/docs/") && uri.endsWith("/preview"));
    }
}
