package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lixin.capability.digiwin.e10.response.po.PurchaseOrderReadResponseData;
import com.lixin.capability.digiwin.e10.response.po.PurchaseOrderReadResponseDataPurchaseOrderD;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PurchaseOrderReadMappingTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void directSupplyPreservesBooleanTextNullAndMissing() throws Exception {
        String json = "{\"purchase_order_detail\":[{\"direct_supply\":false,"
                + "\"purchase_receipt_info\":[{\"doc_no_seq\":1,\"stock_in_close_code\":\"0\"}]},"
                + "{\"direct_supply\":true},{\"direct_supply\":\"N\"},{\"direct_supply\":null},{}]}";
        List<PurchaseOrderReadResponseDataPurchaseOrderD> lines =
                PurchaseOrderReadResponseData.from(mapper.readTree(json)).getPurchaseOrderDetail();
        assertEquals("false", lines.get(0).getDirectSupply());
        assertTrue(lines.get(0).getSource().get("direct_supply").isBoolean());
        assertEquals("0", lines.get(0).getPurchaseReceiptInfo().get(0).getStockInCloseCode());
        assertEquals("true", lines.get(1).getDirectSupply());
        assertEquals("N", lines.get(2).getDirectSupply());
        assertTrue(lines.get(2).getSource().get("direct_supply").isTextual());
        assertNull(lines.get(3).getDirectSupply());
        assertTrue(lines.get(3).getSource().get("direct_supply").isNull());
        assertNull(lines.get(4).getDirectSupply());
        assertFalse(lines.get(4).getSource().has("direct_supply"));
    }

    @Test
    void rejectsUnrelatedKindsWithoutChangingOtherReaders() {
        for (String field : new String[]{"\"direct_supply\":0", "\"direct_supply\":{}",
                "\"direct_supply\":[]", "\"item_name\":false"}) {
            assertThrows(IllegalArgumentException.class, () ->
                    PurchaseOrderReadResponseDataPurchaseOrderD.from(mapper.readTree("{" + field + "}")));
        }
    }
}
