package com.smarterp.identity;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import java.util.List;

@Mapper
public interface AccountMapper extends BaseMapper<Account> {
    @Select("SELECT permission FROM sys_role_permission WHERE role_code = #{role} ORDER BY permission")
    List<String> permissions(String role);
}
