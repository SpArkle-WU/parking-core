package cn.parkops.mcp.security;

public final class McpRequestContext {
    private static final ThreadLocal<String> AUTHORIZATION = new ThreadLocal<>();

    private McpRequestContext() {}

    public static void setAuthorization(String authorization) { AUTHORIZATION.set(authorization); }
    public static String authorization() {
        String value = AUTHORIZATION.get();
        if (value == null || !value.startsWith("Bearer ") || value.length() <= 7 || value.length() > 4096) {
            throw new IllegalStateException("MCP请求缺少有效登录凭据");
        }
        return value;
    }
    public static void clear() { AUTHORIZATION.remove(); }
}
