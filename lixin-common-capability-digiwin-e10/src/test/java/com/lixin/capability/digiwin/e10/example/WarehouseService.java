package com.lixin.capability.digiwin.e10.example;

import com.lixin.capability.digiwin.e10.E10GatewayRegistry;
import com.lixin.capability.digiwin.e10.request.po.PurchaseArrivalConfirmRequest;
import com.lixin.capability.digiwin.e10.response.po.PurchaseArrivalConfirmResponseData;
import com.lixin.capability.digiwin.e10.gateway.po.PurchaseArrivalGateway;
import org.springframework.stereotype.Service;
import java.util.List;

/** 应用侧构造器注入示例，单次调用，不编排业务或关闭共享资源。 */
@Service
public class WarehouseService {
    private final E10GatewayRegistry registry;

    public WarehouseService(E10GatewayRegistry registry) {
        this.registry = registry;
    }

    public List<PurchaseArrivalConfirmResponseData> confirmArrival(PurchaseArrivalConfirmRequest request) {
        return registry.get(PurchaseArrivalGateway.class).confirm(request).getRecords();
    }
}
