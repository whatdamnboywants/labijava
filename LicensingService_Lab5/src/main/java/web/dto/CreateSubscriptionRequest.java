package web.dto;

import java.util.List;
import model.CloudSync;

public record CreateSubscriptionRequest(String email, String phone, String ownerName, String type,
                                        String planName, double basePrice, Integer licensesCount,
                                        List<CloudSync> options) {}
