package com.enterprise.exhibition.participation.excel;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.Data;

/**
 * 参展 Excel 数据模型
 */
@Data
public class ParticipationExcelData {

    @ExcelProperty("企业名称")
    @ColumnWidth(25)
    private String enterpriseName;

    @ExcelProperty("展会名称")
    @ColumnWidth(30)
    private String exhibitionName;

    @ExcelProperty("展位面积")
    @ColumnWidth(12)
    private String boothArea;

    @ExcelProperty("已收金额")
    @ColumnWidth(15)
    private String receivedAmount;

    @ExcelProperty("收款状态")
    @ColumnWidth(15)
    private String paymentStatus;

    @ExcelProperty("参展状态")
    @ColumnWidth(12)
    private String status;

    @ExcelProperty("备注")
    @ColumnWidth(30)
    private String remark;
}
