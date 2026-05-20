<template>
  <div class="condition-group">
    <div class="logic-toggle">
      <label>
        <input type="radio" :checked="localGroup.logic === 'AND'" @change="setLogic('AND')" />
        AND
      </label>
      <label>
        <input type="radio" :checked="localGroup.logic === 'OR'" @change="setLogic('OR')" />
        OR
      </label>
    </div>

    <div v-for="(cond, index) in localGroup.conditions" :key="index" class="condition-row">
      <input
        :value="cond.field"
        placeholder="字段名"
        @input="updateCondition(index, 'field', $event.target.value)"
      />
      <select
        :value="cond.operator"
        @change="updateCondition(index, 'operator', $event.target.value)"
      >
        <option v-for="op in operators" :key="op.value" :value="op.value">
          {{ op.label }}
        </option>
      </select>
      <input
        v-if="!noValueOperators.includes(cond.operator)"
        :value="cond.value"
        placeholder="值"
        @input="updateCondition(index, 'value', $event.target.value)"
      />
      <button class="remove-condition" @click="removeCondition(index)">×</button>
    </div>

    <button class="add-condition-btn" @click="addCondition">+ 添加条件</button>
  </div>
</template>

<script setup>
import { reactive, watch } from 'vue'

const props = defineProps({
  conditionGroup: {
    type: Object,
    required: true
  }
})

const emit = defineEmits(['update'])

// 防抖定时器
let debounceTimer = null

function debouncedEmit() {
  clearTimeout(debounceTimer)
  debounceTimer = setTimeout(() => {
    emitUpdate()
  }, 300)
}

const operators = [
  { value: 'EQ', label: '等于' },
  { value: 'NE', label: '不等于' },
  { value: 'GT', label: '大于' },
  { value: 'GE', label: '大于等于' },
  { value: 'LT', label: '小于' },
  { value: 'LE', label: '小于等于' },
  { value: 'CONTAINS', label: '包含' },
  { value: 'NOT_CONTAINS', label: '不包含' },
  { value: 'IS_EMPTY', label: '为空' },
  { value: 'IS_NOT_EMPTY', label: '不为空' }
]

const noValueOperators = ['IS_EMPTY', 'IS_NOT_EMPTY']

const localGroup = reactive({
  logic: props.conditionGroup.logic || 'AND',
  conditions: [...(props.conditionGroup.conditions || [])]
})

watch(() => props.conditionGroup, (val) => {
  localGroup.logic = val.logic || 'AND'
  localGroup.conditions = [...(val.conditions || [])]
}, { deep: true })

function setLogic(logic) {
  localGroup.logic = logic
  debouncedEmit()
}

function addCondition() {
  localGroup.conditions.push({ field: '', operator: 'EQ', value: '' })
  debouncedEmit()
}

function removeCondition(index) {
  localGroup.conditions.splice(index, 1)
  debouncedEmit()
}

function updateCondition(index, key, value) {
  localGroup.conditions[index] = { ...localGroup.conditions[index], [key]: value }
  debouncedEmit()
}

function emitUpdate() {
  emit('update', {
    logic: localGroup.logic,
    conditions: [...localGroup.conditions]
  })
}
</script>
