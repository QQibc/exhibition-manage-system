package com.enterprise.exhibition.enterprise.controller;

import com.alibaba.excel.EasyExcel;
import com.enterprise.exhibition.common.annotation.OperLog;
import com.enterprise.exhibition.common.result.ApiResult;
import com.enterprise.exhibition.common.result.PageResult;
import com.enterprise.exhibition.enterprise.dto.EnterprisePageQueryDTO;
import com.enterprise.exhibition.enterprise.dto.EnterpriseSaveDTO;
import com.enterprise.exhibition.enterprise.dto.EnterpriseStatusDTO;
import com.enterprise.exhibition.enterprise.dto.EnterpriseUpdateDTO;
import com.enterprise.exhibition.enterprise.excel.EnterpriseExcelData;
import com.enterprise.exhibition.enterprise.excel.EnterpriseExcelListener;
import com.enterprise.exhibition.enterprise.mapper.EnterpriseMapper;
import com.enterprise.exhibition.enterprise.service.EnterpriseService;
import com.enterprise.exhibition.enterprise.vo.EnterpriseVO;
import com.enterprise.exhibition.common.exception.BusinessException;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/enterprise")
public class EnterpriseController {

    private final EnterpriseService enterpriseService;
    private final EnterpriseMapper enterpriseMapper;

    @Value("${upload.path:uploads}")
    private String uploadPath;

    @Value("${upload.domain:http://localhost:8080}")
    private String uploadDomain;

    @PostMapping("/page")
    public ApiResult<PageResult<EnterpriseVO>> page(@RequestBody EnterprisePageQueryDTO queryDTO) {
        return ApiResult.success(enterpriseService.page(queryDTO));
    }

    @GetMapping("/{id}")
    public ApiResult<EnterpriseVO> detail(@PathVariable Long id) {
        return ApiResult.success(enterpriseService.detail(id));
    }

    @PostMapping
    @OperLog(module = "企业管理", type = "CREATE", description = "新增企业")
    public ApiResult<Void> save(@Valid @RequestBody EnterpriseSaveDTO saveDTO) {
        enterpriseService.save(saveDTO);
        return ApiResult.success(null);
    }

    @PutMapping
    @OperLog(module = "企业管理", type = "UPDATE", description = "修改企业")
    public ApiResult<Void> update(@Valid @RequestBody EnterpriseUpdateDTO updateDTO) {
        enterpriseService.update(updateDTO);
        return ApiResult.success(null);
    }

    @DeleteMapping("/{id}")
    @OperLog(module = "企业管理", type = "DELETE", description = "删除企业")
    public ApiResult<Void> delete(@PathVariable Long id) {
        enterpriseService.delete(id);
        return ApiResult.success(null);
    }

    @PutMapping("/{id}/status")
    public ApiResult<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody EnterpriseStatusDTO statusDTO) {
        enterpriseService.updateStatus(id, statusDTO);
        return ApiResult.success(null);
    }

    /**
     * 导出企业数据到 Excel
     */
    @GetMapping("/export")
    public void exportExcel(HttpServletResponse response) throws IOException {
        // 设置响应头
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String fileName = URLEncoder.encode("企业数据", StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + fileName + ".xlsx");

        // 获取所有企业数据
        List<EnterpriseExcelData> dataList = enterpriseService.getExportData();

        // 写入 Excel
        EasyExcel.write(response.getOutputStream(), EnterpriseExcelData.class)
                .sheet("企业数据")
                .doWrite(dataList);
    }

    /**
     * 从 Excel 导入企业数据
     */
    @PostMapping("/import")
    public ApiResult<Map<String, Integer>> importExcel(@RequestParam("file") MultipartFile file) throws IOException {
        EnterpriseExcelListener listener = new EnterpriseExcelListener(enterpriseMapper);
        EasyExcel.read(file.getInputStream(), EnterpriseExcelData.class, listener).sheet().doRead();

        Map<String, Integer> result = new HashMap<>();
        result.put("success", listener.getSuccessCount());
        result.put("fail", listener.getFailCount());
        return ApiResult.success(result);
    }

    /**
     * 下载导入模板
     */
    @GetMapping("/template")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String fileName = URLEncoder.encode("企业导入模板", StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + fileName + ".xlsx");

        // 写入空模板
        EasyExcel.write(response.getOutputStream(), EnterpriseExcelData.class)
                .sheet("企业数据")
                .doWrite(List.of());
    }

    /**
     * 上传图片
     */
    @PostMapping("/upload/image")
    public ApiResult<String> uploadImage(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }

        String originalFilename = file.getOriginalFilename();
        if (!StringUtils.hasText(originalFilename)) {
            throw new BusinessException("文件名不能为空");
        }

        String extension = getFileExtension(originalFilename);
        if (!isImageFile(extension)) {
            throw new BusinessException("只支持上传图片格式的文件");
        }

        long fileSize = file.getSize();
        if (fileSize > 2 * 1024 * 1024) {
            throw new BusinessException("图片大小不能超过2MB");
        }

        try {
            String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
            String fileName = UUID.randomUUID().toString().replace("-", "") + extension;
            String relativePath = "images/" + datePath + "/" + fileName;
            
            Path uploadDir = Paths.get(uploadPath, "images", datePath);
            if (!Files.exists(uploadDir)) {
                Files.createDirectories(uploadDir);
            }

            Path filePath = uploadDir.resolve(fileName);
            file.transferTo(filePath.toFile());

            String fileUrl = uploadDomain + "/" + relativePath;
            log.info("文件上传成功: {}", fileUrl);
            return ApiResult.success(fileUrl);
        } catch (IOException e) {
            log.error("文件上传失败", e);
            throw new BusinessException("文件上传失败: " + e.getMessage());
        }
    }

    private String getFileExtension(String filename) {
        int lastDotIndex = filename.lastIndexOf(".");
        if (lastDotIndex == -1) {
            return "";
        }
        return filename.substring(lastDotIndex).toLowerCase();
    }

    private boolean isImageFile(String extension) {
        return extension.equals(".jpg") || extension.equals(".jpeg") ||
                extension.equals(".png") || extension.equals(".gif") ||
                extension.equals(".bmp") || extension.equals(".webp");
    }
}
