<template>
  <div>
    <div class="panel">
      <h3>角色与数据权限说明</h3>
      <p style="color:var(--ink-2);font-size:13px;margin-bottom:12px">当前版本使用固定六角色；班级仅作为学生资料字段，不作为数据权限层级。</p>
      <table class="tbl">
        <thead><tr><th>角色</th><th>数据可见范围</th><th>典型权限</th></tr></thead>
        <tbody>
          <tr v-for="role in roles" :key="role.code">
            <td>{{ role.name }}</td>
            <td>{{ role.dataScope }}</td>
            <td>{{ role.permissions.join('、') }}</td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { roleProfiles } from '../../config/roleCatalog'

const roles = Object.entries(roleProfiles).map(([code, role]) => ({ code, ...role }))
</script>
