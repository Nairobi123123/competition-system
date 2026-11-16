<template>
  <el-card>
    <h3 style="margin:0 0 16px;">用户管理（系统管理员）</h3>
    <el-empty description="演示版：用户数据由 SQL 脚本初始化，此页面展示用户列表占位" />
    <el-table :data="list" stripe v-if="list.length">
      <el-table-column prop="username" label="账号" />
      <el-table-column prop="realName" label="姓名" />
      <el-table-column prop="userType" label="角色" />
    </el-table>
  </el-card>
</template>

<script setup>
import { ref } from 'vue'
const list = ref([])
</script>
