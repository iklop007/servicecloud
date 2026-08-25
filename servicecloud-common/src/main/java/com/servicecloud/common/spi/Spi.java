package com.servicecloud.common.spi;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 扩展点实现声明, 用法与 Dubbo 的 @SPI 类似:
 * 实现类标注扩展名, 通过 {@link SpiLoader} 按名字加载, 支持业务方插拔扩展
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Spi {

    /** 扩展名, 全局唯一 */
    String value();
}
