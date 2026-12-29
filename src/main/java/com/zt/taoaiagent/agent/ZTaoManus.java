package com.zt.taoaiagent.agent;

import com.zt.taoaiagent.advisor.MyLoggerAdvisor;
import com.zt.taoaiagent.agent.model.AgentState;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * 鱼皮的 AI 超级智能体（拥有自主规划能力，可以直接使用）
 */
@Component
public class ZTaoManus extends ToolCallAgent {

    public ZTaoManus(ToolCallback[] allTools, @Qualifier("deepSeekChatModel") ChatModel deepSeekChatModel) {
        super(allTools);
        this.setName("ZTaoManus");
        String SYSTEM_PROMPT = """
                You are ZTaoManus, an all-capable AI assistant, aimed at solving any task presented by the user.
                You have various tools at your disposal that you can call upon to efficiently complete complex requests.
                """;
        this.setSystemPrompt(SYSTEM_PROMPT);
        String NEXT_STEP_PROMPT = """
                Based on user needs, proactively select the most appropriate tool or combination of tools.
                For complex tasks, you can break down the problem and use different tools step by step to solve it.
                After using each tool, clearly explain the execution results and suggest the next steps.
                If you want to stop the interaction at any point, use the `terminate` tool/function call.
                """;
        this.setNextStepPrompt(NEXT_STEP_PROMPT);
        this.setMaxSteps(20);
        // 初始化 AI 对话客户端
        ChatClient chatClient = ChatClient.builder(deepSeekChatModel)
                .defaultAdvisors(new MyLoggerAdvisor())
                .build();
        this.setChatClient(chatClient);
    }

    /**
     * 每次任务结束（正常完成、异常或超时）后复位运行态，
     * 保证单例代理可以被下一次请求复用，同时避免上一轮会话消息残留
     */
    @Override
    protected void cleanup() {
        super.cleanup();
        this.setState(AgentState.IDLE);
        this.setCurrentStep(0);
        this.getMessageList().clear();
    }
}
