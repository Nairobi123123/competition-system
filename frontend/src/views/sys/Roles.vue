<template>
  <div>
    <div class="panel">
      <h3>角色与数据权限说明</h3>
      <p style="color:var(--ink-2);font-size:13px;margin-bottom:12px">当前版本使用固定六角色；数据权限按学校—学院—专业—班级隔离，评审专家只能查看本人任务和本人评分。</p>
      <table class="tbl">
        <thead><tr><th>角色</th><th>数据可见范围</th><th>典型权限</th></tr></thead>
        <tbody>
          <tr><td>学生（队员 / 队长）</td><td>本人相关数据</td><td>报名、组队、提交作品、查看结果与学分</td></tr>
          <tr><td>指导教师</td><td>本人指导的队伍与学生</td><td>确认指导、审核所指导报名</td></tr>
          <tr><td>学院管理员</td><td>本学院数据</td><td>报名审核、获奖初核、学分院级审核、本院统计</td></tr>
          <tr><td>学校管理员</td><td>全校数据</td><td>竞赛库、届次通知、校级审核、规则配置、统计公示</td></tr>
          <tr><td>评审专家</td><td>被分配的评审任务</td><td>在线打分、评语，提交后锁定</td></tr>
          <tr><td>系统管理员</td><td>系统配置数据</td><td>组织、账号、角色、菜单、字典、流程、系统参数</td></tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
</script>
