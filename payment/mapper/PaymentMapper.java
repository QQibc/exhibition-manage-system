package com.enterprise.exhibition.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.exhibition.payment.entity.Payment;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PaymentMapper extends BaseMapper<Payment> {
}
