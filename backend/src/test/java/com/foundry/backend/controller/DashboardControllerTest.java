package com.foundry.backend.controller;

import com.foundry.backend.dto.DashboardSummaryResponse;
import com.foundry.backend.dto.DashboardSummaryResponse.RecentOrderSummary;
import com.foundry.backend.entity.OrderStatus;
import com.foundry.backend.service.DashboardService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DashboardController.class)
@WithMockUser(roles = "OWNER")
class DashboardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DashboardService dashboardService;

    @Test
    void shouldReturnDashboardSummary() throws Exception {
        when(dashboardService.getSummary()).thenReturn(new DashboardSummaryResponse(
                4L, 2L, 10L, 3L, 5L, 2L,
                new BigDecimal("180.00"),
                new BigDecimal("54.75"),
                new BigDecimal("125.25"),
                List.of(new RecentOrderSummary(1L, "ORD-1048", OrderStatus.NEW, new BigDecimal("60.00")))));

        mockMvc.perform(get("/api/dashboard/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openOrders").value(2))
                .andExpect(jsonPath("$.totalRevenue").value(180.00))
                .andExpect(jsonPath("$.grossProfit").value(125.25))
                .andExpect(jsonPath("$.recentOrders[0].orderNumber").value("ORD-1048"));
    }
}
