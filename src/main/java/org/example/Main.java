package org.example;

import io.vertx.core.*;
import io.vertx.core.http.HttpServerOptions;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.handler.TimeoutHandler;

import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.util.concurrent.TimeUnit;

public class Main {

    public static void main(String[] args) {
        // 根据 CPU 核心数优化 Vert.x 配置
        int processorCount = Runtime.getRuntime().availableProcessors();

        // 配置 Vert.x 选项，启用 Java 22 特性
        VertxOptions options = new VertxOptions()
                // 事件循环线程数：对于 Java 22，推荐设置为 CPU 核心数的 2 倍
                .setEventLoopPoolSize(processorCount * 2)
                // 工作线程池大小：根据应用需求调整
                .setWorkerPoolSize(processorCount * 10)
                // 启用阻塞检查，及时发现性能问题
                .setBlockedThreadCheckInterval(1)
                .setBlockedThreadCheckIntervalUnit(TimeUnit.SECONDS)
                // 最大阻塞时间
                .setMaxEventLoopExecuteTime(50)
                .setMaxEventLoopExecuteTimeUnit(TimeUnit.MILLISECONDS)
                // 启用 Java 22 支持的异步 DNS 解析
                .setPreferNativeTransport(true);


        // 创建 Vert.x 实例
        Vertx vertx = Vertx.vertx(options);

        // 创建 HTTP 服务器配置，优化性能
        HttpServerOptions serverOptions = new HttpServerOptions()
                // 启用 TCP 保持连接
                .setTcpKeepAlive(true)
                // 启用 TCP 无延迟（禁用 Nagle 算法）
                .setTcpNoDelay(true)
                // 调整接收缓冲区大小
                .setReceiveBufferSize(1024 * 64)
                // 调整发送缓冲区大小
                .setSendBufferSize(1024 * 64)
                // 启用复用端口（在多核系统上提升性能）
                .setReusePort(true)
                // 启用 SO_REUSEADDR
                .setReuseAddress(true)
                // 设置连接超时
                .setIdleTimeout(30)
                .setIdleTimeoutUnit(TimeUnit.SECONDS);

        // 创建路由
        Router router = Router.router(vertx);

        // 设置请求超时
        router.route().handler(TimeoutHandler.create(5000)); // 5秒超时

        // 根路径处理
        router.get("/").handler(ctx -> {
            ctx.response()
                    .putHeader("content-type", "text/plain")
                    .end("Hello from Vert.x on Java 22!");
        });

        // 健康检查端点
        router.get("/health").handler(ctx -> {
            ctx.response()
                    .putHeader("content-type", "application/json")
                    .end("{\"status\": \"UP\"}");
        });

        // 启动 HTTP 服务器
        vertx.createHttpServer(serverOptions)
                .requestHandler(router)
                .listen(8080, result -> {
                    if (result.succeeded()) {
                        System.out.println("Server started on port 8080");
                        System.out.println("Java version: " + System.getProperty("java.version"));
                        System.out.println("Event loop threads: " + options.getEventLoopPoolSize());
                        System.out.println("Worker threads: " + options.getWorkerPoolSize());
                    } else {
                        System.err.println("Failed to start server: " + result.cause());
                    }
                });

        // 优雅关闭处理
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("Shutting down...");
            vertx.close().onComplete(ar -> {
                if (ar.succeeded()) {
                    System.out.println("Server stopped successfully");
                } else {
                    System.err.println("Error stopping server: " + ar.cause());
                }
            });
        }));
    }
}
