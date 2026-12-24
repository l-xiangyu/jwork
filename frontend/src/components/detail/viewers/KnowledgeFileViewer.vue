<template>
  <div class="knowledge-file-viewer" data-testid="knowledge-file-viewer">
    <div v-if="!detailData" class="viewer-empty" data-testid="knowledge-empty">
      暂无知识库检索详情
    </div>

    <template v-else>
      <section class="summary-card" data-testid="knowledge-summary">
        <h3 class="summary-title">知识库检索详情</h3>
        <p class="summary-query">查询：{{ detailData.query || '-' }}</p>
        <div class="summary-badges">
          <span class="badge" :class="statusClass">{{ statusText }}</span>
          <span class="badge muted">
            文档 {{ shownDocs }}/{{ totalDocs }}
          </span>
          <span class="badge muted">
            片段 {{ shownSnippets }}/{{ totalSnippets }}
          </span>
        </div>
        <p v-if="summaryMessage" class="summary-message">{{ summaryMessage }}</p>
      </section>

      <div v-if="detailData.truncated" class="notice warn" data-testid="knowledge-truncated">
        结果已截断，仅展示部分召回内容
      </div>

      <div v-if="detailData.status === 'error'" class="notice error" data-testid="knowledge-error">
        {{ errorMessage }}
      </div>

      <div v-if="detailData.status === 'empty'" class="notice empty" data-testid="knowledge-status-empty">
        {{ summaryMessage || '没有检索到相关知识库内容' }}
      </div>

      <article
        v-for="(doc, index) in documents"
        :key="docKey(doc, index)"
        class="document-card"
        data-testid="knowledge-document-card"
      >
        <div class="document-header">
          <div class="document-title">{{ docTitle(doc) }}</div>
          <span class="document-rank">#{{ doc.rank != null ? doc.rank : index + 1 }}</span>
        </div>
        <div class="document-meta">
          <span>{{ doc.knowledge_base_name || doc.knowledge_code || '-' }}</span>
          <span v-if="doc.document_code">document_code: {{ doc.document_code }}</span>
        </div>

        <div v-if="!doc.snippets || !doc.snippets.length" class="snippet-empty">
          该文档没有返回片段详情
        </div>

        <div v-else class="snippet-list">
          <div
            v-for="(snippet, sIndex) in doc.snippets"
            :key="snippet.rank + '-' + sIndex"
            class="snippet-card"
            data-testid="knowledge-snippet"
          >
            <div class="snippet-meta">
              <span>片段 #{{ snippet.rank != null ? snippet.rank : sIndex + 1 }}</span>
              <span>Score {{ formatScore(snippet.score) }}</span>
              <span>{{ snippet.word_count || 0 }} 字</span>
              <span v-if="snippet.truncated">已截断</span>
            </div>
            <div class="snippet-text">{{ snippet.text || '-' }}</div>
          </div>
        </div>
      </article>
    </template>
  </div>
</template>

<script>
import { getKnowledgeSearchDetailData } from '@/utils/documentFilePreview'

export default {
  name: 'KnowledgeFileViewer',
  props: {
    data: { type: Object, default: null },
  },
  computed: {
    detailData() {
      return getKnowledgeSearchDetailData(this.data)
    },
    documents() {
      const docs = this.detailData && this.detailData.documents
      return Array.isArray(docs) ? docs : []
    },
    summary() {
      return (this.detailData && this.detailData.summary) || {}
    },
    summaryMessage() {
      return this.summary.message || ''
    },
    shownDocs() {
      return this.summary.shown_document_count != null
        ? this.summary.shown_document_count
        : this.documents.length
    },
    totalDocs() {
      return this.summary.document_count != null
        ? this.summary.document_count
        : this.documents.length
    },
    shownSnippets() {
      return this.summary.shown_snippet_count || 0
    },
    totalSnippets() {
      return this.summary.snippet_count || 0
    },
    statusText() {
      switch (this.detailData && this.detailData.status) {
        case 'success': return '检索成功'
        case 'empty': return '未检索到结果'
        case 'error': return '检索失败'
        default: return '详情'
      }
    },
    statusClass() {
      switch (this.detailData && this.detailData.status) {
        case 'success': return 'success'
        case 'empty': return 'neutral'
        case 'error': return 'error'
        default: return 'neutral'
      }
    },
    errorMessage() {
      const err = this.detailData && this.detailData.error
      return (err && err.message) || this.summaryMessage || '知识库检索失败'
    },
  },
  methods: {
    docKey(doc, index) {
      return `${doc.knowledge_code || ''}:${doc.document_code || ''}:${index}`
    },
    docTitle(doc) {
      return doc.document_name || doc.document_code || '未命名文档'
    },
    formatScore(score) {
      if (typeof score !== 'number' || Number.isNaN(score)) return '-'
      return score.toFixed(2)
    },
  },
}
</script>

<style scoped>
.knowledge-file-viewer {
  height: 100%;
  overflow: auto;
  padding: 16px 20px;
  background: #f9fafb;
}
.summary-card {
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  padding: 16px;
  margin-bottom: 12px;
}
.summary-title {
  margin: 0 0 6px;
  font-size: 16px;
  font-weight: 600;
  color: #111827;
}
.summary-query {
  margin: 0 0 10px;
  font-size: 13px;
  color: #6b7280;
  word-break: break-word;
}
.summary-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.badge {
  font-size: 11px;
  padding: 2px 8px;
  border-radius: 4px;
}
.badge.success { background: #ecfdf5; color: #047857; }
.badge.error { background: #fef2f2; color: #b91c1c; }
.badge.neutral, .badge.muted { background: #f3f4f6; color: #6b7280; }
.summary-message {
  margin: 10px 0 0;
  font-size: 13px;
  color: #6b7280;
}
.notice {
  border-radius: 8px;
  padding: 10px 12px;
  font-size: 13px;
  margin-bottom: 12px;
}
.notice.warn { background: #fffbeb; border: 1px solid #fde68a; color: #b45309; }
.notice.error { background: #fef2f2; border: 1px solid #fecaca; color: #b91c1c; }
.notice.empty {
  background: #fff;
  border: 1px solid #e5e7eb;
  color: #6b7280;
  text-align: center;
  padding: 24px;
}
.document-card {
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  padding: 14px;
  margin-bottom: 12px;
}
.document-header {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: flex-start;
}
.document-title {
  font-size: 15px;
  font-weight: 600;
  color: #111827;
  word-break: break-word;
}
.document-rank {
  flex-shrink: 0;
  font-size: 11px;
  background: #f3f4f6;
  color: #6b7280;
  padding: 2px 6px;
  border-radius: 4px;
}
.document-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 6px;
  font-size: 11px;
  color: #9ca3af;
}
.snippet-empty {
  margin-top: 12px;
  padding: 10px;
  background: #f3f4f6;
  border-radius: 6px;
  font-size: 13px;
  color: #6b7280;
}
.snippet-list {
  margin-top: 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.snippet-card {
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  padding: 10px;
  background: #fafafa;
}
.snippet-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 11px;
  color: #9ca3af;
  margin-bottom: 6px;
}
.snippet-text {
  font-size: 13px;
  line-height: 1.6;
  color: #374151;
  white-space: pre-wrap;
  word-break: break-word;
}
.viewer-empty {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #9ca3af;
  font-size: 14px;
}
</style>
