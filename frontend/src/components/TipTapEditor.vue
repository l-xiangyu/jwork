<template>
  <div class="tiptap-editor" v-if="editor">
    <div class="te-toolbar">
      <button @click="editor.chain().focus().toggleBold().run()" :class="{ active: editor.isActive('bold') }" title="粗体"><b>B</b></button>
      <button @click="editor.chain().focus().toggleItalic().run()" :class="{ active: editor.isActive('italic') }" title="斜体"><i>I</i></button>
      <button @click="editor.chain().focus().toggleUnderline().run()" :class="{ active: editor.isActive('underline') }" title="下划线"><u>U</u></button>
      <button @click="editor.chain().focus().toggleStrike().run()" :class="{ active: editor.isActive('strike') }" title="删除线"><s>S</s></button>
      <span class="te-sep"></span>
      <button @click="editor.chain().focus().toggleHeading({ level: 1 }).run()" :class="{ active: editor.isActive('heading', { level: 1 }) }">H1</button>
      <button @click="editor.chain().focus().toggleHeading({ level: 2 }).run()" :class="{ active: editor.isActive('heading', { level: 2 }) }">H2</button>
      <button @click="editor.chain().focus().toggleHeading({ level: 3 }).run()" :class="{ active: editor.isActive('heading', { level: 3 }) }">H3</button>
      <span class="te-sep"></span>
      <button @click="editor.chain().focus().toggleBulletList().run()" :class="{ active: editor.isActive('bulletList') }" title="无序列表">•</button>
      <button @click="editor.chain().focus().toggleOrderedList().run()" :class="{ active: editor.isActive('orderedList') }" title="有序列表">1.</button>
      <button @click="editor.chain().focus().toggleBlockquote().run()" :class="{ active: editor.isActive('blockquote') }" title="引用">❝</button>
      <button @click="editor.chain().focus().toggleCodeBlock().run()" :class="{ active: editor.isActive('codeBlock') }" title="代码块">&lt;/&gt;</button>
      <span class="te-sep"></span>
      <button @click="addLink" title="链接">🔗</button>
      <button @click="addImage" title="图片">🖼</button>
      <button @click="editor.chain().focus().setHorizontalRule().run()" title="分割线">—</button>
      <span class="te-sep"></span>
      <button @click="editor.chain().focus().undo().run()" :disabled="!editor.can().undo()" title="撤销">↩</button>
      <button @click="editor.chain().focus().redo().run()" :disabled="!editor.can().redo()" title="重做">↪</button>
    </div>
    <editor-content :editor="editor" class="te-content" />
  </div>
</template>

<script>
import { Editor, EditorContent } from '@tiptap/vue-2'
import StarterKit from '@tiptap/starter-kit'
import Image from '@tiptap/extension-image'
import TextAlign from '@tiptap/extension-text-align'

export default {
  name: 'TipTapEditor',
  components: { EditorContent },
  props: {
    value: { type: String, default: '' },
    editable: { type: Boolean, default: true },
    placeholder: { type: String, default: '开始编辑...' }
  },
  data() {
    return { editor: null };
  },
  watch: {
    value(newVal) {
      if (this.editor && newVal !== this.editor.getHTML()) {
        this.editor.commands.setContent(newVal || '', false);
      }
    }
  },
  mounted() {
    this.editor = new Editor({
      extensions: [
        StarterKit.configure({
          heading: { levels: [1, 2, 3] },
          link: { openOnClick: false, HTMLAttributes: { class: 'te-link' } },
        }),
        Image.configure({ inline: true, allowBase64: true }),
        TextAlign.configure({ types: ['heading', 'paragraph'] })
      ],
      content: this.value || '',
      editable: this.editable,
      onUpdate: ({ editor }) => {
        const html = editor.getHTML();
        const text = editor.getText();
        this.$emit('input', html);
        this.$emit('update:text', text);
        this.$emit('update:json', editor.getJSON());
      }
    });
  },
  beforeDestroy() {
    if (!this.editor || this.editor.isDestroyed) {
      this.editor = null
      return
    }
    try {
      this.editor.destroy()
    } catch (e) {
      console.warn('[TipTapEditor] destroy skipped:', e && e.message ? e.message : e)
    }
    this.editor = null
  },
  methods: {
    addLink() {
      const url = window.prompt('链接地址:');
      if (url) {
        this.editor.chain().focus().extendMarkRange('link').setLink({ href: url }).run();
      }
    },
    addImage() {
      const url = window.prompt('图片地址:');
      if (url) {
        this.editor.chain().focus().setImage({ src: url }).run();
      }
    },
    getHTML() { return this.editor ? this.editor.getHTML() : ''; },
    getText() { return this.editor ? this.editor.getText() : ''; },
    setContent(content) { if (this.editor) this.editor.commands.setContent(content || ''); }
  }
};
</script>

<style scoped>
.tiptap-editor {
  border: 1px solid #e0e0e0;
  border-radius: 10px;
  overflow: hidden;
  background: #fff;
  display: flex;
  flex-direction: column;
}
.te-toolbar {
  display: flex;
  align-items: center;
  gap: 2px;
  padding: 8px 10px;
  border-bottom: 1px solid #e8e8e8;
  background: #fafafa;
  flex-wrap: wrap;
}
.te-toolbar button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 28px;
  height: 28px;
  border: 1px solid transparent;
  border-radius: 5px;
  background: none;
  cursor: pointer;
  font-size: 13px;
  color: #555;
  transition: all .12s;
  padding: 0 8px;
}
.te-toolbar button:hover { background: #f0f0f0; color: #333; }
.te-toolbar button.active { background: #ede9fe; color: #7c5cfc; border-color: #7c5cfc; }
.te-toolbar button:disabled { opacity: .3; cursor: not-allowed; }
.te-sep {
  width: 1px;
  height: 20px;
  background: #ddd;
  margin: 0 4px;
}
.te-content {
  flex: 1;
  padding: 16px;
  overflow-y: auto;
  min-height: 200px;
  outline: none;
}
.te-content :deep(p) { margin: 0 0 8px; line-height: 1.7; }
.te-content :deep(h1) { font-size: 1.8em; margin: 16px 0 8px; }
.te-content :deep(h2) { font-size: 1.3em; margin: 14px 0 6px; }
.te-content :deep(h3) { font-size: 1.1em; margin: 12px 0 4px; }
.te-content :deep(blockquote) { border-left: 3px solid #7c5cfc; padding-left: 12px; color: #666; margin: 8px 0; }
.te-content :deep(pre) { background: #1a1a2e; color: #e0e0e0; padding: 12px 16px; border-radius: 8px; overflow-x: auto; font-size: .9em; }
.te-content :deep(code) { background: #f0f0f0; padding: 2px 6px; border-radius: 4px; font-size: .9em; }
.te-content :deep(pre code) { background: none; padding: 0; }
.te-content :deep(img) { max-width: 100%; border-radius: 6px; }
.te-content :deep(ul), .te-content :deep(ol) { padding-left: 20px; margin: 8px 0; }
.te-content :deep(li) { margin-bottom: 4px; }
.te-content :deep(a.te-link) { color: #7c5cfc; text-decoration: underline; cursor: pointer; }
.te-content :deep(hr) { border: none; border-top: 1px solid #ddd; margin: 16px 0; }
.te-content:focus { outline: none; }
</style>
