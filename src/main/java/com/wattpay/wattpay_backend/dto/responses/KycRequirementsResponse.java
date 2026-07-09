package com.wattpay.wattpay_backend.dto.responses;

import com.wattpay.wattpay_backend.dto.Enums.KycTier;
import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class KycRequirementsResponse {
    private KycTier currentTier;
    private KycTier nextTier;
    private boolean highestTier;
    private List<String> requirements;
}
