package com.smartcontrol.cloud;

import java.security.Principal;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/devices")
class DeviceController {
    private final CatalogMapper catalog;
    DeviceController(CatalogMapper catalog) { this.catalog = catalog; }

    @GetMapping
    List<CatalogMapper.Device> devices(Principal principal, @RequestParam(required=false) Long workshopId,
                                       @RequestParam(defaultValue="") String code) {
        return catalog.devices(principal.getName(), workshopId, code.strip());
    }
    @GetMapping("/{id}")
    ResponseEntity<CatalogMapper.Device> detail(Principal principal,@PathVariable long id) {
        return ResponseEntity.ofNullable(catalog.device(principal.getName(), id));
    }
}
