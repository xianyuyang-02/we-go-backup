package com.cong.wego.service;


import com.baomidou.mybatisplus.extension.service.IService;
import com.cong.wego.model.entity.Report;

public interface ReportService extends IService<Report> {

    /**
     * 校验
     *
     * @param report
     * @param add
     */
    void validReport(Report report, boolean add);
}
