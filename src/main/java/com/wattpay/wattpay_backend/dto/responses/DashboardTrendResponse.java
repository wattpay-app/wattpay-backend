package com.wattpay.wattpay_backend.dto.responses;

import lombok.AllArgsConstructor;
import lombok.Data;
import java.util.List;

@Data
@AllArgsConstructor
public class DashboardTrendResponse {
    private List<String> categories;
    private List<Long> users;
    private List<Long> transactions;
}
