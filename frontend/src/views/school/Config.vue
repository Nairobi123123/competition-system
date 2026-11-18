<template>
  <div>
    <div class="panel">
      <h3>数据字典说明（当前为系统内置）</h3>
      <table class="tbl">
        <thead><tr><th>字典编码</th><th>名称</th><th>取值</th></tr></thead>
        <tbody>
          <tr><td>comp_level</td><td>竞赛级别</td><td>国际级 / 国家级 / 省级 / 校级</td></tr>
          <tr><td>comp_category</td><td>竞赛类别</td><td>创新创业 / 学科专业 / 科技学术 / 技能 / 文体艺术</td></tr>
          <tr><td>team_type</td><td>参赛形式</td><td>个人赛 / 团队赛</td></tr>
          <tr><td>award_level</td><td>获奖等级</td><td>特等奖 / 一等奖 / 二等奖 / 三等奖 / 优秀奖</td></tr>
          <tr><td>audit_status</td><td>审核状态</td><td>待提交 / 审批中 / 通过 / 不通过</td></tr>
        </tbody>
      </table>
    </div>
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
    </div>
  </div>
</template>

<script setup>
</script>
