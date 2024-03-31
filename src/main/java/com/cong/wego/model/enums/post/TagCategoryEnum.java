package com.cong.wego.model.enums.post;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 标签分类枚举
 *
 * @author yang
 */
public enum TagCategoryEnum {

    GRADE("年级"),
    PLACE("地点"),
    MAJOR("专业"),
    PERSONALITY("性格特点");

    private final String value;

    TagCategoryEnum(String value) {
        this.value = value;
    }

    /**
     * 获取值列表
     * @return
     */
    public static List<String> getValues() {
        return Arrays.stream(values()).map(item -> item.value).collect(Collectors.toList());
    }

    public String getValue() {
        return value;
    }
}
