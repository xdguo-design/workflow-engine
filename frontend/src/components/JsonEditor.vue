<template>
  <div class="json-editor" ref="editorRef"></div>
</template>

<script setup>
import { ref, onMounted, watch, onBeforeUnmount } from 'vue'
import { EditorView, basicSetup } from 'codemirror'
import { json } from '@codemirror/lang-json'
import { autocompletion } from '@codemirror/autocomplete'
import { createSchemaCompleter } from '../completion/schemaCompleter.js'

const props = defineProps({
  modelValue: {
    type: String,
    default: '{}'
  },
  schema: {
    type: Object,
    default: null
  },
  readonly: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['update:modelValue'])

const editorRef = ref(null)
let view = null

onMounted(() => {
  const extensions = [
    basicSetup,
    json(),
    autocompletion({
      override: props.schema ? [createSchemaCompleter(props.schema)] : []
    }),
    EditorView.updateListener.of((update) => {
      if (update.docChanged) {
        emit('update:modelValue', update.state.doc.toString())
      }
    })
  ]

  if (props.readonly) {
    extensions.push(EditorView.editable.of(false))
    extensions.push(EditorView.theme({
      '&': { backgroundColor: '#f5f5f5' }
    }))
  }

  view = new EditorView({
    doc: props.modelValue,
    extensions: extensions,
    parent: editorRef.value
  })
})

watch(() => props.schema, (newSchema) => {
  if (view && editorRef.value) {
    view.destroy()
    const extensions = [
      basicSetup,
      json(),
      autocompletion({
        override: newSchema ? [createSchemaCompleter(newSchema)] : []
      }),
      EditorView.updateListener.of((update) => {
        if (update.docChanged) {
          emit('update:modelValue', update.state.doc.toString())
        }
      })
    ]

    if (props.readonly) {
      extensions.push(EditorView.editable.of(false))
      extensions.push(EditorView.theme({
        '&': { backgroundColor: '#f5f5f5' }
      }))
    }

    view = new EditorView({
      doc: props.modelValue,
      extensions: extensions,
      parent: editorRef.value
    })
  }
})

watch(() => props.modelValue, (newValue) => {
  if (view && view.state.doc.toString() !== newValue) {
    view.dispatch({
      changes: {
        from: 0,
        to: view.state.doc.length,
        insert: newValue || ''
      }
    })
  }
})

onBeforeUnmount(() => {
  if (view) {
    view.destroy()
  }
})
</script>

<style scoped>
.json-editor {
  border: 1px solid #ddd;
  border-radius: 4px;
  overflow: hidden;
}

.json-editor :deep(.cm-editor) {
  height: auto;
  min-height: 120px;
  font-size: 12px;
  font-family: 'Consolas', 'Monaco', monospace;
}

.json-editor :deep(.cm-scroller) {
  overflow: auto;
}

.json-editor :deep(.cm-content) {
  padding: 8px;
}

.json-editor :deep(.cm-focused) {
  outline: none;
}

.json-editor :deep(.cm-line) {
  padding: 0;
}
</style>
