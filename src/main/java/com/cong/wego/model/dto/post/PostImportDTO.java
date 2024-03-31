package com.cong.wego.model.dto.post;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * 帖子 Excel 导入封装类
 *
 * @author yang
 */
@Data
public class PostImportDTO implements Serializable {

    /**
     * 年龄
     */
    @ExcelProperty("年龄")
    private Integer age;

    /**
     * 性别（0-男, 1-女）
     */
    @ExcelProperty("性别")
    private Integer gender;


    /**
     * 年级
     */
    @ExcelProperty("年级")
    private String grade;

    /**
     * 宿舍地址
     */
    @ExcelProperty("宿舍地址")
    private String place;

    /**
     * 专业
     */
    @ExcelProperty("专业")
    private String major;

    /**
     * 联系方式
     */
    @ExcelProperty("联系方式")
    private String contact;

    /**
     * 性格特点
     */
    @ExcelProperty("性格特点")
    private String personality;

    /**
     * 内容（个人介绍）
     */
    @ExcelProperty("个人介绍")
    private String content;

    /**
     * 照片地址
     */
    @ExcelProperty("照片地址")
    private String photo;

}