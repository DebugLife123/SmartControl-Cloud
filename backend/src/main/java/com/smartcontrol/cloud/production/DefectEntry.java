package com.smartcontrol.cloud.production;

import com.baomidou.mybatisplus.annotation.*;

@TableName("defect_code")
public class DefectEntry {
    @TableId public String code;
    public String name;
    public String severity;
    public String disposition;
    public Boolean enabled;
}
