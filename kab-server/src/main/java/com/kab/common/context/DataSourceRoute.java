package com.kab.common.context;

/**
 * 数据源路由（Web 池 / 异步池）。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §1.2 决策 D（异步管道独立线程 + 独立连接池）。
 *
 * <p>异步消费者在执行前调用 {@link #useAsync()}，执行完毕后调用 {@link #clear()}。
 */
public final class DataSourceRoute {

    /** Web 请求线程池 */
    public static final String WEB = "web";

    /** 异步管道线程池 */
    public static final String ASYNC = "async";

    private static final ThreadLocal<String> ROUTE = new ThreadLocal<>();

    private DataSourceRoute() {
    }

    /** 切换到异步连接池。 */
    public static void useAsync() {
        ROUTE.set(ASYNC);
    }

    /** 切回默认（Web）连接池。 */
    public static void useWeb() {
        ROUTE.set(WEB);
    }

    /** 当前路由键；未设置时返回 WEB。 */
    public static String current() {
        String route = ROUTE.get();
        return route == null ? WEB : route;
    }

    /** 清理（线程复用前必须调用）。 */
    public static void clear() {
        ROUTE.remove();
    }
}
