package com.enterprise.exhibition.payment.excel;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.Data;

/**
 * 收款 Excel 数据模型
 */
@Data
public class PaymentExcelData {

    @ExcelProperty("企业名称")
    @ColumnWidth(25)
    private String enterpriseName;

    @ExcelProperty("展会名称")
    @ColumnWidth(30)
    private String exhibitionName;

    @ExcelProperty("应收金额")
    @ColumnWidth(15)
    private String receivableAmount;

    @ExcelProperty("已收金额")
    @ColumnWidth(15)
    private String receivedAmount;

    @ExcelProperty("完成率(%)")
    @ColumnWidth(12)
    private Integer completionRate;

    @ExcelProperty("收款状态")
    @ColumnWidth(15)
    private String paymentStatus;

    @ExcelProperty("备注")
    @ColumnWidth(30)
    private String remark;
}
