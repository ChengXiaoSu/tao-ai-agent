package com.zt.taoaiagent.rag;


import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.reader.markdown.MarkdownDocumentReader;
import org.springframework.ai.reader.markdown.config.MarkdownDocumentReaderConfig;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;

import org.springframework.ai.document.Document;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 本地知识库的 Markdown 文档加载器。
 * <p>
 * 负责扫描 classpath 下的 Markdown 文档，按配置切分为 {@link Document} 片段并附加来源文件名元数据，
 * 供 {@link LoveAppVectorStoreInitializer} 在应用启动后做向量化写入。
 */
@Component
@Slf4j
public class LoveAppDocumentLoader {

    /**
     * 资源路径解析器，用于按路径模式（如 classpath:document/*.md）批量匹配资源。
     */
    private final ResourcePatternResolver resourcePatternResolver;

    public LoveAppDocumentLoader(ResourcePatternResolver resourcePatternResolver) {
        this.resourcePatternResolver = resourcePatternResolver;

    }

    /**
     * 加载 classpath:document/ 目录下的全部 Markdown 文档并切分为文档片段。
     * <p>
     * 切分规则：遇到水平分割线（---）即切成新的 Document，忽略代码块与引用块内容，
     * 并为每个片段附加名为 filename 的元数据（值为来源文件名），便于 RAG 检索时溯源。
     * 读取异常时只记录错误日志、不向上抛出，返回已成功加载的片段。
     *
     * @return 所有已加载的文档片段列表；目录下没有匹配文档时返回空列表
     */
    public List<Document> loadMarkdowns() {
        List<Document> allDocuments = new ArrayList<>();
        try {
            // 这里可以修改为你要加载的多个Markdown文档的路径模式
            Resource[] resources = resourcePatternResolver.getResources("classpath:document/*.md");
            for (Resource resource : resources) {
                // 记录来源文件名，后续作为元数据写入每个文档片段，检索时可据此定位出处
                String filename = resource.getFilename();
                // 提取文档倒数第三和第二字作为文档名称
                String status = filename.substring(filename.length() - 6, filename.length() - 4);
                // 构建读取器配置：按水平分割线切分文档，忽略代码块和引用块，并附加来源文件名
                MarkdownDocumentReaderConfig config = MarkdownDocumentReaderConfig.builder()
                        .withHorizontalRuleCreateDocument(true)   // 遇到水平分割线(---)时切成新的 Document
                        .withIncludeCodeBlock(false)              // 忽略代码块内容
                        .withIncludeBlockquote(false)             // 忽略引用块内容
                        .withAdditionalMetadata("filename", filename) // 给每个 Document 附加来源文件名元数据
                        .withAdditionalMetadata("status", status)
                        .build();
                MarkdownDocumentReader reader = new MarkdownDocumentReader(resource, config);
                // reader.get() 按上述规则把 Markdown 拆分为多个文档片段，合并到结果列表
                allDocuments.addAll(reader.get());
            }
        } catch (IOException e) {
            // 资源读取失败只记录日志，异常不向上抛出，避免阻断应用启动
            log.error("Markdown 文档加载失败", e);
        }
        return allDocuments;
    }
}
