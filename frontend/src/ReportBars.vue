<script setup>
import { onMounted, onBeforeUnmount, watch, ref } from 'vue';
import { init, use } from 'echarts/core';
import { BarChart } from 'echarts/charts';
import { GridComponent } from 'echarts/components';
import { CanvasRenderer } from 'echarts/renderers';
use([BarChart, GridComponent, CanvasRenderer]);
const props = defineProps({ rows: Array, percent: Boolean });
const host = ref(null);
let chart, observer;
function draw() {
  chart.setOption({
    animation: false,
    grid: { left: 8, right: 52, top: 10, bottom: 8, containLabel: true },
    xAxis: { type: 'value', max: props.percent ? 100 : undefined, minInterval: 1, show: false },
    yAxis: { type: 'category', inverse: true, data: props.rows.map(r => r.name), axisLine: {show:false}, axisTick: {show:false}, axisLabel:{width:130,overflow:'truncate'} },
    series: [{ type: 'bar', barMaxWidth: 16, data: props.rows.map(r => r.value), showBackground:true,
      backgroundStyle:{color:'#eff3f8'}, itemStyle: {color: props.percent ? '#245bcc' : '#167567'},
      label: {show:true, position:'right', formatter: p => p.value + (props.percent ? '%' : '')} }]
  });
}
onMounted(() => { chart = init(host.value); draw(); observer = new ResizeObserver(() => chart.resize()); observer.observe(host.value); });
watch(() => props.rows, () => { if (chart) draw(); });
onBeforeUnmount(() => { observer?.disconnect(); chart?.dispose(); });
</script>
<template>
  <div
    ref="host"
    aria-hidden="true"
    :style="{height: Math.max(80,rows.length * 34 + 20) + 'px'}"
  />
</template>
