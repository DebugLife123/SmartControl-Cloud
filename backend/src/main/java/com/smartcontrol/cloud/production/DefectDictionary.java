package com.smartcontrol.cloud.production;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.stereotype.Service;

@Mapper interface DefectMapper extends BaseMapper<DefectEntry> {}
@Service
class DefectDictionary {
    private final DefectMapper entries;
    DefectDictionary(DefectMapper entries){this.entries=entries;}
    List<DefectEntry> enabled(){return entries.selectList(new QueryWrapper<DefectEntry>().eq("enabled",true).orderByAsc("code"));}
    boolean allowed(String code){var entry=entries.selectById(code);return entry!=null && Boolean.TRUE.equals(entry.enabled);}
}
