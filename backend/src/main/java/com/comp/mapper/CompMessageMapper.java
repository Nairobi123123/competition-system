package com.comp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.comp.entity.CompMessage;
import org.apache.ibatis.annotations.Mapper; // 🔥 导入 Mapper 注解

@Mapper // 🔥 加上这个注解
public interface CompMessageMapper extends BaseMapper<CompMessage> {}