<template>
  <div>
    <div class="panel">
      <h3>审批流程说明（当前为固定状态机）</h3>
      <table class="tbl">
        <thead><tr><th>流程</th><th>审批层级</th><th>办理时限</th></tr></thead>
        <tbody>
          <tr><td>报名审核</td><td>指导教师 → 学院 → 学校复核 / 推荐</td><td>3 个工作日 / 节点（可配）</td></tr>
          <tr><td>获奖核验</td><td>学院初核 → 学校复核</td><td>3 个工作日</td></tr>
          <tr><td>学分认定</td><td>学院审核 → 教务处终审</td><td>5 个工作日</td></tr>
        </tbody>
      </table>
      <p style="color:var(--ink-3);font-size:12.5px;margin-top:12px;">当前版本以简单状态机实现，节点与时限可配置化预留。</p>
    </div>
  </div>
</template>

<script setup>
</script>
