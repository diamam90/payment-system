package com.example.individualsapi.mapper;

import com.example.individuals.dto.RequiredField;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface RequiredFieldMapper {

    @Mapping(target = "valuesOptions", expression = "java(java.util.Collections.emptyList())")
    RequiredField toResponse(com.example.payment.dto.RequiredField response);
}
