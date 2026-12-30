package com.zt.taoaiagent.controller;

import com.zt.taoaiagent.agent.ZTaoManus;
import com.zt.taoaiagent.app.LoveApp;
import jakarta.annotation.Resource;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

import java.io.IOException;

@RestController
@RequestMapping("/ai")
public class AiController {

    @Resource
    private LoveApp loveApp;

    @Resource
    private ToolCallback[] allTools;

    @Resource
    @Qualifier("deepSeekChatModel")
    private ChatModel deepSeekChatModel;

    /**
     * 同步调用 AI 恋爱大师应用。
     * <p>
     * 请求线程会阻塞等待大模型生成完整回答后一次性返回纯文本（响应 Content-Type 为 text/plain）。
     * 服务端内部调用 {@code loveApp.doChat(message, chatId)}，即 ChatClient 的 call() 同步调用链：
     * 读取该 chatId 的历史记忆 → 拼接系统提示词与用户消息 → 请求 DeepSeek → 写入记忆 → 返回结果。
     * 适用场景：对实时性要求不高、希望一次拿到完整答案的调用方。
     * 缺点：生成过程不可见，回答较长时首字等待时间（TTFT）长，容易造成“卡住”的错觉，前端体验较差。
     *
     * @param message 用户本轮输入的对话内容，作为查询参数传递
     * @param chatId  会话唯一标识，用于关联多轮对话记忆；相同 chatId 会累积上下文，不同 chatId 相互隔离
     * @return 大模型生成的完整回复文本
     */
    @GetMapping("/love_app/chat/sync")
    public String doChatWithLoveAppSync(String message, String chatId) {
        return loveApp.doChat(message, chatId);
    }

    /**
     * 以 Flux&lt;String&gt; 流式调用 AI 恋爱大师应用。
     * <p>
     * 通过 {@code produces = MediaType.TEXT_EVENT_STREAM_VALUE} 将响应声明为 SSE（text/event-stream）。
     * 本项目为 Spring MVC（Servlet 栈），返回的 Flux 由框架的 ReactiveTypeHandler 适配为流式写出：
     * 每从 Flux 中发射一个元素，就向 HTTP 响应写入一条 SSE 的 data 事件（形如 {@code data:分片\n\n}），
     * 数据何时产生、何时推送完全由模型生成速度驱动，实现前端“打字机”式的逐段输出效果。
     * 注意：Flux 是惰性的，方法返回时模型调用尚未开始，只有客户端订阅（建立连接）后才真正触发。
     *
     * @param message 用户本轮输入的对话内容
     * @param chatId  会话唯一标识，用于关联多轮对话记忆
     * @return 由模型增量输出片段组成的 Flux 数据流（每个元素为一段新增文本，不一定构成完整句子）
     */
    @GetMapping(value = "/love_app/chat/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> doChatWithLoveAppSSE(String message, String chatId) {
        return loveApp.doChatByStream(message, chatId);
    }

    /**
     * 以 Flux&lt;ServerSentEvent&lt;String&gt;&gt; 流式调用 AI 恋爱大师应用。
     * <p>
     * 与上一个 Flux&lt;String&gt; 接口本质上相同，区别在于把每个分片显式包装成 ServerSentEvent 对象后再返回，
     * 从而可以控制 SSE 协议中的完整字段：data（数据）、event（事件名）、id（消息编号）、
     * retry（重连间隔）、comment（注释行）。本方法仅设置了 data，因此线上传输格式与 Flux&lt;String&gt; 版本一致；
     * 当需要向前端发送多种事件类型（如区分“思考中 / 内容 / 结束”）或支持断线续传时，应使用这种写法。
     *
     * @param message 用户本轮输入的对话内容
     * @param chatId  会话唯一标识，用于关联多轮对话记忆
     * @return 元素为 ServerSentEvent 的流，每个事件携带一段模型增量文本
     */
    @GetMapping(value = "/love_app/chat/server_sent_event")
    public Flux<ServerSentEvent<String>> doChatWithLoveAppServerSentEvent(String message, String chatId) {
        return loveApp.doChatByStream(message, chatId)
                .map(chunk -> ServerSentEvent.<String>builder()
                        .data(chunk)
                        .build());
    }

    /**
     * 以 SseEmitter 推送方式流式调用 AI 恋爱大师应用（Spring MVC 原生流式方案）。
     * <p>
     * 与返回 Flux 的接口不同，SseEmitter 不经过响应式适配层，而是由业务代码手动控制流式写出：
     * <ol>
     *   <li>先创建 SseEmitter 并设置 3 分钟（180000ms）超时，随后立刻将其作为返回值交给 Spring MVC，
     *       由容器负责保持 HTTP 长连接打开；</li>
     *   <li>拿到 LoveApp 返回的 Flux 后调用 subscribe 订阅：每收到一个分片就执行 send(chunk) 写入连接；
     *       流正常结束触发 complete() 关闭连接，流异常触发 completeWithError() 让容器以错误方式结束响应。</li>
     * </ol>
     * 注意：subscribe 的回调默认在数据源发射线程上执行，若回调处理较慢，生产环境建议通过 publishOn
     * 指定独立调度器，避免占用容器请求线程。
     *
     * @param message 用户本轮输入的对话内容
     * @param chatId  会话唯一标识，用于关联多轮对话记忆
     * @return SseEmitter，Spring MVC 会将其注册为 SSE 响应并保持连接，直到 complete / 异常 / 超时
     */
    @GetMapping(value = "/love_app/chat/sse_emitter")
    public SseEmitter doChatWithLoveAppServerSseEmitter(String message, String chatId) {
        // 创建一个超时时间较长的 SseEmitter
        SseEmitter sseEmitter = new SseEmitter(180000L); // 3 分钟超时
        // 获取 Flux 响应式数据流并且直接通过订阅推送给 SseEmitter
        loveApp.doChatByStream(message, chatId)
                .subscribe(chunk -> {
                    try {
                        sseEmitter.send(chunk);
                    } catch (IOException e) {
                        sseEmitter.completeWithError(e);
                    }
                }, sseEmitter::completeWithError, sseEmitter::complete);
        // 返回
        return sseEmitter;
    }

    /**
     * 流式调用 Manus 超级智能体（ZTaoManus，具备自主规划与工具调用能力的 ReAct Agent）。
     * <p>
     * 每次请求都会新建一个 ZTaoManus 实例（注入全部本地工具 ToolCallback[] 与 deepSeekChatModel），
     * 避免多个并发请求共享 Agent 内部的状态、步骤计数和消息列表。
     * {@code zTaoManus.runStream(message)} 内部使用 CompletableFuture 异步执行
     * “思考 → 选择工具 → 执行 → 观察结果”的多步推理循环：每完成一步就通过 SseEmitter 把该步结果推送给前端，
     * 整体最长 5 分钟超时，并在完成/超时回调中复位状态与清理消息，保证实例状态干净。
     *
     * @param message 用户交给智能体的任务描述
     * @return SseEmitter，前端连接后可实时收到每一步的执行进展，直到代理停止（调用 terminate 工具或达到最大步骤）
     */
    @GetMapping("/manus/chat")
    public SseEmitter doChatWithManus(String message) {
        ZTaoManus zTaoManus = new ZTaoManus(allTools, deepSeekChatModel);
        return zTaoManus.runStream(message);
    }
}
