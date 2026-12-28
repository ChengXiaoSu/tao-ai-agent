package com.zt.taoaiagent.rag;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;

@SpringBootTest
public class PgVectorVectorStoreConfigTest {

    /**
     * 容器中存在多个 VectorStore Bean（pgVectorVectorStore / loveAppVectorStore），
     * 必须用 @Qualifier 显式指定，不能依赖 @Resource “字段名 == Bean 名”的隐式匹配：
     * 字段一旦重命名就会退化为按类型注入，触发 NoUniqueBeanDefinitionException。
     */
    @Autowired
    @Qualifier("pgVectorVectorStore")
    private VectorStore pgVectorVectorStore;

    @Test
    void test() {
        List<Document> documents = List.of(
                new Document("Spring AI rocks!! Spring AI rocks!! Spring AI rocks!! Spring AI rocks!! Spring AI rocks!!", Map.of("meta1", "meta1")),
                new Document("The World is Big and Salvation Lurks Around the Corner"),
                new Document("You walk forward facing the past and you turn back toward the future.", Map.of("meta2", "meta2")));
        // 添加文档
        pgVectorVectorStore.add(documents);
        // 相似度查询
        List<Document> results = pgVectorVectorStore.similaritySearch(SearchRequest.builder().query("Spring").topK(5).build());
        // 无结果时 Spring AI 返回空列表而非 null，assertNotNull 会恒真（假绿）
        assertFalse(results.isEmpty());
    }
}
