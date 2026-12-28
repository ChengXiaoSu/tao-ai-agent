package com.zt.taoaiagent.rag;


import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MyTokenTextSplitter {
    /**
     * 使用默认参数切分文档。
     * <p>
     * 默认规则：每个片段约 800 Token；片段长度超过 350 个字符才按标点细分；
     * 长度不足 5 的片段不参与向量化；单文档最多切出 10000 个片段；保留片段间的分隔符。
     *
     * @param documents 待切分的原始文档列表
     * @return 切分后的文档片段列表
     */
    public List<Document> splitDocuments(List<Document> documents) {
        TokenTextSplitter splitter = new TokenTextSplitter();
        return splitter.apply(documents);
    }

    /**
     * 使用自定义参数切分文档（更小的片段粒度，供本地知识库向量化使用）。
     * <p>
     * 构造参数依次对应：
     * 1) chunkSize=200：每个片段的目标 Token 数，片段越小检索粒度越细；
     * 2) minChunkSizeChars=100：片段不足 100 个字符时不再按标点细分；
     * 3) minChunkLengthToEmbed=10：长度不超过 10 的过短片段直接丢弃，不做向量化；
     * 4) maxNumChunks=5000：单个文档最多切出的片段数，防止异常文档无限切分；
     * 5) keepSeparator=true：保留片段间的分隔符，维持文本可读性。
     *
     * @param documents 待切分的原始文档列表
     * @return 切分后的文档片段列表
     */
    public List<Document> splitCustomized(List<Document> documents) {
        // 200 Token/片段，最少 100 字符，长度 <=10 不嵌入，最多 5000 片段，保留分隔符
        TokenTextSplitter splitter = new TokenTextSplitter(200, 100, 10, 5000, true);
        return splitter.apply(documents);
    }
}

