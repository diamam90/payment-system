package com.example.individualsapi.mapper;

import com.example.individuals.dto.PaymentMethodResponse;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring", uses = RequiredFieldMapper.class)
public interface PaymentMethodMapper {

    PaymentMethodResponse toResponse(com.example.payment.dto.PaymentMethodResponse response);
}
