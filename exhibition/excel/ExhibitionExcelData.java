package com.enterprise.exhibition.exhibition.excel;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 展会 Excel 数据模型
 */
@Data
public class ExhibitionExcelData {

    @ExcelProperty("展会名称")
    @ColumnWidth(30)
    private String name;

    @ExcelProperty("展会地点")
    @ColumnWidth(20)
    private String location;

    @ExcelProperty("展会类型")
    @ColumnWidth(15)
    private String type;

    @ExcelProperty("目标面积")
    @ColumnWidth(15)
    private String targetArea;

    @ExcelProperty("目标金额")
    @ColumnWidth(15)
    private String targetAmount;

    @ExcelProperty("展会状态")
    @ColumnWidth(12)
    private String status;

    @ExcelProperty("开始时间")
    private LocalDateTime startTime;

    @ExcelProperty("结束时间")
    private LocalDateTime endTime;

    @ExcelProperty("备注")
    @ColumnWidth(30)
    private String remark;
}
