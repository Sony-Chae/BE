package com.sonchae.stock.mapper;

import com.sonchae.stock.mapper.dto.InitialStock;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface StockMapper {

    /** report_no 로 상품을 찾아 재고 행이 없을 때만 넣는다. 이미 있으면 현재 재고를 유지한다. */
    int insertInitialIfAbsent(@Param("stocks") List<InitialStock> stocks);
}
