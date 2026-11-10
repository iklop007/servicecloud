package com.servicecloud.open.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.servicecloud.open.entity.OpenApp;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface OpenAppMapper extends BaseMapper<OpenApp> {

    /**
     * 开放 API 签名校验时按 appKey 查应用: 不带租户条件(调用方通过签名证明身份)
     */
    @Select("SELECT * FROM open_app WHERE app_key = #{appKey} AND deleted = 0")
    OpenApp selectByAppKey(@Param("appKey") String appKey);
}
