package com.sonchae.category.mapper;

import com.sonchae.category.domain.Category;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CategoryMapper {

    List<Category> findAll();
}
