<script setup>
import { ref } from "vue";
import { api } from "./session.js";
import { feedback } from "./production.js";
const props = defineProps({ ticket: { type: Number, required: true } });
const question = ref("设备出现温度超限，应先检查哪些部位？");
const answer = ref(null),
  busy = ref(false),
  error = ref("");
async function ask() {
  if (!question.value.trim() || busy.value) return;
  busy.value = true;
  answer.value = null;
  error.value = "";
  try {
    answer.value = await api(`/repairs/${props.ticket}/advice`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ question: question.value.trim() }),
    });
  } catch (e) {
    error.value = feedback(e);
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <section class="panel block">
    <h2>维修手册助手</h2>
    <form
      class="formgrid"
      @submit.prevent="ask"
    >
      <label>排查问题<input
        v-model="question"
        maxlength="400"
        required
      ></label>
      <div>
        <button
          class="primary"
          :disabled="busy"
        >
          {{ busy ? "正在查阅手册…" : "查看排查建议" }}
        </button>
      </div>
    </form>
    <p
      v-if="error"
      role="alert"
    >
      {{ error }}
    </p>
    <article
      v-if="answer"
      aria-live="polite"
    >
      <p class="scope">
        {{ answer.model }} · {{ answer.alarm }}
      </p>
      <p>{{ answer.suggestion }}</p>
      <details
        v-for="source in answer.citations"
        :key="source.manualId + source.section"
        class="notice"
      >
        <summary>
          查看引用 · {{ source.manualId }} v{{ source.version }} §{{
            source.section
          }}
        </summary>
        <h3>{{ source.title }}</h3>
        <p>{{ source.body }}</p>
      </details>
    </article>
  </section>
</template>
