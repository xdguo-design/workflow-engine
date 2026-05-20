<template>
  <div class="execution-player" v-if="store.executionSteps.length > 0">
    <div class="player-header">
      <span class="player-title">执行回放</span>
      <span class="player-step-info">
        步骤 {{ currentStep + 1 }} / {{ store.executionSteps.length }}
        <template v-if="currentStepData">
          — {{ nodeTypeLabel(currentStepData.nodeType) }}「{{ currentStepData.nodeName || currentStepData.nodeId }}」
        </template>
      </span>
    </div>

    <div class="player-progress" @click="seekStep($event)">
      <div class="player-progress-bar" :style="{ width: progressPercent + '%' }"></div>
      <div
        v-for="(step, idx) in store.executionSteps"
        :key="idx"
        class="player-progress-dot"
        :class="{
          active: idx <= currentStep,
          current: idx === currentStep
        }"
        :style="{ left: (store.executionSteps.length > 1 ? (idx / (store.executionSteps.length - 1) * 100) : 50) + '%' }"
      ></div>
    </div>

    <div class="player-controls">
      <button class="player-btn" @click="goFirst" :disabled="currentStep <= 0">⏮</button>
      <button class="player-btn" @click="goPrev" :disabled="currentStep <= 0">◀</button>
      <button class="player-btn play-btn" @click="togglePlay">{{ isPlaying ? '⏸' : '▶' }}</button>
      <button class="player-btn" @click="goNext" :disabled="currentStep >= store.executionSteps.length - 1">▶</button>
      <button class="player-btn" @click="goLast" :disabled="currentStep >= store.executionSteps.length - 1">⏭</button>
      <div class="player-speed">
        <select v-model="playSpeed">
          <option value="2000">0.5x</option>
          <option value="1000">1x</option>
          <option value="500">2x</option>
          <option value="333">3x</option>
        </select>
      </div>
    </div>

    <div v-if="currentStepData" class="player-detail">
      <div v-if="currentStepData.ruleMatched" class="detail-rule">
        <span class="detail-label">规则匹配：</span>
        <span class="rule-tag">{{ currentStepData.ruleMatched }}</span>
      </div>
      <div class="detail-context">
        <div class="context-col">
          <span class="detail-label">输入</span>
          <pre>{{ formatJson(currentStepData.inputContext) }}</pre>
        </div>
        <div class="context-col">
          <span class="detail-label">输出</span>
          <pre>{{ formatJson(currentStepData.outputContext) }}</pre>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onUnmounted } from 'vue'
import { useWorkflowStore } from '../stores/workflow.js'

const store = useWorkflowStore()
const emit = defineEmits(['stepChange'])

const currentStep = ref(0)
const isPlaying = ref(false)
const playSpeed = ref(1000)
let playTimer = null

const currentStepData = computed(() => {
  const steps = store.executionSteps
  if (steps.length === 0 || currentStep.value >= steps.length) return null
  return steps[currentStep.value]
})

const progressPercent = computed(() => {
  const total = store.executionSteps.length
  if (total <= 1) return 100
  return (currentStep.value / (total - 1)) * 100
})

watch(currentStep, (val) => {
  emit('stepChange', val)
})

watch(() => store.executionSteps, (steps) => {
  if (steps.length > 0) {
    currentStep.value = 0
    stopPlay()
  }
}, { deep: true })

onUnmounted(() => {
  stopPlay()
})

function togglePlay() {
  if (isPlaying.value) {
    stopPlay()
  } else {
    startPlay()
  }
}

function startPlay() {
  if (currentStep.value >= store.executionSteps.length - 1) {
    currentStep.value = 0
  }
  isPlaying.value = true
  playTimer = setInterval(() => {
    if (currentStep.value < store.executionSteps.length - 1) {
      currentStep.value++
    } else {
      stopPlay()
    }
  }, parseInt(playSpeed.value))
}

function stopPlay() {
  isPlaying.value = false
  if (playTimer) {
    clearInterval(playTimer)
    playTimer = null
  }
}

function goPrev() { if (currentStep.value > 0) { stopPlay(); currentStep.value-- } }
function goNext() { if (currentStep.value < store.executionSteps.length - 1) { stopPlay(); currentStep.value++ } }
function goFirst() { stopPlay(); currentStep.value = 0 }
function goLast() { stopPlay(); currentStep.value = store.executionSteps.length - 1 }

function seekStep(event) {
  const rect = event.currentTarget.getBoundingClientRect()
  const ratio = (event.clientX - rect.left) / rect.width
  const idx = Math.round(ratio * (store.executionSteps.length - 1))
  stopPlay()
  currentStep.value = Math.max(0, Math.min(idx, store.executionSteps.length - 1))
}

function formatJson(str) {
  if (!str) return '-'
  try { return JSON.stringify(JSON.parse(str), null, 2) } catch { return str }
}

function nodeTypeLabel(type) {
  const map = { START: '开始', END: '结束', TASK: '任务', CONDITION: '条件' }
  return map[type] || type
}
</script>

<style scoped>
.execution-player {
  background: white;
  border-top: 1px solid #ddd;
  border-radius: 8px 8px 0 0;
  box-shadow: 0 -4px 16px rgba(0, 0, 0, 0.08);
  overflow: hidden;
}

.player-header {
  padding: 10px 16px;
  background: #f8f9fa;
  border-bottom: 1px solid #eee;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.player-title {
  font-weight: 600;
  font-size: 13px;
}

.player-step-info {
  font-size: 12px;
  color: #666;
}

.player-progress {
  position: relative;
  height: 20px;
  background: #f0f0f0;
  cursor: pointer;
  margin: 8px 16px 0;
  border-radius: 10px;
}

.player-progress-bar {
  position: absolute;
  top: 0;
  left: 0;
  height: 100%;
  background: #e0f2f1;
  border-radius: 10px;
  transition: width 0.3s ease;
}

.player-progress-dot {
  position: absolute;
  top: 50%;
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: #ccc;
  transform: translate(-50%, -50%);
  transition: all 0.2s;
  z-index: 1;
}

.player-progress-dot.active {
  background: #00bcd4;
}

.player-progress-dot.current {
  background: #00838f;
  width: 14px;
  height: 14px;
  box-shadow: 0 0 6px rgba(0, 188, 212, 0.5);
}

.player-controls {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  padding: 8px 16px;
}

.player-btn {
  width: 36px;
  height: 36px;
  border: 1px solid #ddd;
  border-radius: 50%;
  background: white;
  cursor: pointer;
  font-size: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.15s;
}

.player-btn:hover:not(:disabled) {
  background: #f0f0f0;
}

.player-btn:disabled {
  opacity: 0.3;
  cursor: not-allowed;
}

.player-btn.play-btn {
  width: 42px;
  height: 42px;
  background: #00bcd4;
  color: white;
  border-color: #00bcd4;
  font-size: 16px;
}

.player-btn.play-btn:hover:not(:disabled) {
  background: #00acc1;
}

.player-speed select {
  margin-left: 8px;
  padding: 4px 8px;
  border: 1px solid #ddd;
  border-radius: 4px;
  font-size: 12px;
}

.player-detail {
  padding: 8px 16px 12px;
  border-top: 1px solid #eee;
}

.detail-rule {
  margin-bottom: 8px;
  font-size: 12px;
}

.rule-tag {
  display: inline-block;
  padding: 2px 8px;
  background: #fff3e0;
  border: 1px solid #ffb74d;
  border-radius: 10px;
  color: #e65100;
  font-size: 11px;
}

.detail-label {
  font-size: 11px;
  color: #888;
  text-transform: uppercase;
  letter-spacing: 0.5px;
}

.detail-context {
  display: flex;
  gap: 8px;
}

.context-col {
  flex: 1;
}

.context-col pre {
  margin: 4px 0 0;
  padding: 8px;
  background: #f8f9fa;
  border-radius: 4px;
  font-family: 'Consolas', monospace;
  font-size: 11px;
  white-space: pre-wrap;
  word-break: break-all;
  max-height: 120px;
  overflow-y: auto;
}
</style>
