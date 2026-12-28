package com.zt.taoaiagent.rag;


import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.rag.DashScopeDocumentRetriever;
import com.alibaba.cloud.ai.dashscope.rag.DashScopeDocumentRetrieverOptions;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@Slf4j
class LoveAppRagCloudAdvisorConfig {

    //阿里云百炼平台 apikey
    @Value("${tao-ai.api-key}")
    private String dashScopeApiKey;

    /**
     * 基于阿里云百炼云端知识库的 RAG 增强 Advisor。
     * <p>
     * 该 Bean 将"检索 + 增强"封装为 Spring AI 的 Advisor，
     * 挂到 ChatClient 后，每次对话会先到百炼知识库中检索相关内容，
     * 再拼接进提示词交给大模型，让回答有知识库依据，减少模型幻觉。
     *
     * @return 检索增强 Advisor
     */
    @Bean
    public Advisor loveAppRagCloudAdvisor() {
        // 1. 用百炼 API Key 构建 DashScope 客户端，作为访问云端服务的凭证
        DashScopeApi dashScopeApi = DashScopeApi.builder()
                .apiKey(dashScopeApiKey)
                .build();
        // 2. 指定百炼知识库中的索引名称（需与平台上创建的知识库索引名一致）
        final String KNOWLEDGE_INDEX = "恋爱大师";
        // 3. 构建云端文档检索器：调用百炼知识库检索接口，按索引名拉取相关文档
        DocumentRetriever documentRetriever = new DashScopeDocumentRetriever(dashScopeApi,
                DashScopeDocumentRetrieverOptions.builder()
                        .withIndexName(KNOWLEDGE_INDEX)
                        .build());
        // 4. 将检索器包装为 RAG 增强 Advisor，接入 ChatClient 的 Advisor 链
        return RetrievalAugmentationAdvisor.builder()
                .documentRetriever(documentRetriever)
                .build();
    }
}

