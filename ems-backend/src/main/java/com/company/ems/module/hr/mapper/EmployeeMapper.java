package com.company.ems.module.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.company.ems.module.hr.entity.Employee;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface EmployeeMapper extends BaseMapper<Employee> {
}
