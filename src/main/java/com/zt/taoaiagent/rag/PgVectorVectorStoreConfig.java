package com.zt.taoaiagent.rag;


import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.springframework.ai.vectorstore.pgvector.PgVectorStore.PgDistanceType.COSINE_DISTANCE;
import static org.springframework.ai.vectorstore.pgvector.PgVectorStore.PgIndexType.HNSW;

@Configuration
public class PgVectorVectorStoreConfig {

    /**
     * 返回类型必须显式声明为 PgVectorStore（而非接口 VectorStore）：
     * PgVectorStoreAutoConfiguration 的 @ConditionalOnMissingBean 按返回类型 PgVectorStore 判断，
     * 声明为接口时识别不到本 Bean，容器会额外自动装配一个重复的 vectorStore。
     * EmbeddingModel 参数同样用 @Qualifier 显式指定，避免依赖“参数名 == Bean 名”的隐式兜底规则。
     */
    @Bean
    public PgVectorStore pgVectorVectorStore(JdbcTemplate jdbcTemplate,
                                             @Qualifier("dashscopeEmbeddingModel") EmbeddingModel dashscopeEmbeddingModel) {
        return PgVectorStore.builder(jdbcTemplate, dashscopeEmbeddingModel)
                .dimensions(1024)                    // 必须与 DashScope text-embedding-v4 默认输出维度(1024)一致
                .distanceType(COSINE_DISTANCE)       // Optional: defaults to COSINE_DISTANCE
                .indexType(HNSW)                     // Optional: defaults to HNSW
                .initializeSchema(true)              // Optional: defaults to false
                .schemaName("public")                // Optional: defaults to "public"
                .vectorTableName("vector_store")     // Optional: defaults to "vector_store"
                .maxDocumentBatchSize(10000)         // Optional: defaults to 10000
                .build();
    }
}

