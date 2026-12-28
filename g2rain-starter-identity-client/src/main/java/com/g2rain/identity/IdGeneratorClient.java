package com.g2rain.identity;


import com.g2rain.common.model.Result;

/**
 * ID 生成服务客户端契约：雪花 ID 与业务 ID。
 *
 * @author alpha
 * @since 2025/12/30
 */
public interface IdGeneratorClient {

    /**
     * 获取雪花算法生成的全局唯一 ID。
     *
     * @return {@link Result} 包含生成的 {@link Long} 类型 ID
     */
    Result<Long> getSnowflakeId();

    /**
     * 获取业务 ID，可根据业务标签生成。
     *
     * @param bizTag 可选业务标签
     * @return {@link Result} 包含生成的 {@link Long} 类型业务 ID
     */
    Result<Long> getBusinessId(String bizTag);
}
