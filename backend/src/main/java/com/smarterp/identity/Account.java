package com.smarterp.identity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;

@TableName("sys_user")
public class Account {
    @TableId(type = IdType.AUTO)
    public Long id;
    public String username;
    @JsonIgnore
    public String passwordHash;
    @JsonIgnore
    public Long passwordVersion;
    public String roleCode;
}
