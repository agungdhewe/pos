package pos.admin.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "promoitem")
public class PromoEntity {

    @Id
    @Column(name = "promoitem_id")
    private Long promoId;

    @Column(name = "promoitem_code", nullable = false, unique = true, length = 30)
    private String promoCode;

    @Column(name = "promoitem_name", nullable = false, length = 100)
    private String promoName;

    @Column(name = "promoitem_type", nullable = false, length = 30)
    private String promoType;

    @Column(name = "unit_id")
    private Integer unitId;

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "start_at", nullable = false)
    private LocalDateTime startAt;

    @Column(name = "end_at", nullable = false)
    private LocalDateTime endAt;

    @Column(name = "sync_version", nullable = false)
    private Long syncVersion = 1L;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "priority", nullable = false)
    private Integer priority = 100;

    @Column(name = "is_combinable", nullable = false)
    private Boolean isCombinable = false;

    @Column(name = "min_tx_amount", nullable = false)
    private BigDecimal minTxAmount = BigDecimal.ZERO;

    @Column(name = "item_match_mode", nullable = false, length = 20)
    private String itemMatchMode = "MIX_MATCH";

    @Column(name = "trigger_qty", nullable = false, precision = 12, scale = 3)
    private BigDecimal triggerQty = BigDecimal.ONE;

    @Column(name = "reward_qty", nullable = false, precision = 12, scale = 3)
    private BigDecimal rewardQty = BigDecimal.ZERO;

    @Column(name = "discount_type", nullable = false, length = 15)
    private String discountType = "NONE";

    @Column(name = "discount_value", nullable = false)
    private BigDecimal discountValue = BigDecimal.ZERO;

    @Column(name = "bundle_price", precision = 15, scale = 2)
    private BigDecimal bundlePrice;

    @Column(name = "max_discount_amount")
    private BigDecimal maxDiscountAmount;

    @Column(name = "valid_days", length = 20)
    private String validDays;

    @Column(name = "valid_time_from")
    private LocalTime validTimeFrom;

    @Column(name = "valid_time_to")
    private LocalTime validTimeTo;

    @Column(name = "approval_status", nullable = false, length = 20)
    private String approvalStatus = "DRAFT";

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "requested_by")
    private Long requestedBy;

    @Column(name = "requested_at")
    private LocalDateTime requestedAt;

    @Column(name = "approved_by")
    private Long approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "approval_note", length = 255)
    private String approvalNote;

    @Column(name = "cost_bearer", nullable = false, length = 20)
    private String costBearer = "COMPANY";

    @Column(name = "company_share_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal companySharePct = new BigDecimal("100.00");

    @Column(name = "partner_share_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal partnerSharePct = BigDecimal.ZERO;

    @Column(name = "bank_share_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal bankSharePct = BigDecimal.ZERO;

    @Column(name = "funding_bank_note", length = 100)
    private String fundingBankNote;

    @Column(name = "is_multiple", nullable = false)
    private Boolean isMultiple = false;

    @Column(name = "max_multiple_per_tx")
    private Short maxMultiplePerTx;

    @Column(name = "reward_apply_mode", nullable = false, length = 20)
    private String rewardApplyMode = "CHEAPEST";

    @Column(name = "max_usage_total")
    private Integer maxUsageTotal;

    @Column(name = "max_usage_per_site")
    private Integer maxUsagePerSite;

    @Column(name = "max_usage_per_member")
    private Integer maxUsagePerMember;

    @Column(name = "max_usage_per_tx")
    private Integer maxUsagePerTx;

    @Column(name = "discount_value_2", nullable = false, precision = 15, scale = 2)
    private BigDecimal discountValue2 = BigDecimal.ZERO;

    @Column(name = "stack_mode", nullable = false, length = 20)
    private String stackMode = "EXCLUSIVE";

    @Column(name = "stack_group", length = 30)
    private String stackGroup;

    @Column(name = "is_urgent", nullable = false)
    private Boolean isUrgent = false;

    @Column(name = "urgent_reason", length = 255)
    private String urgentReason;

    public Long getPromoId() { return promoId; }
    public void setPromoId(Long promoId) { this.promoId = promoId; }
    public String getPromoCode() { return promoCode; }
    public void setPromoCode(String promoCode) { this.promoCode = promoCode; }
    public String getPromoName() { return promoName; }
    public void setPromoName(String promoName) { this.promoName = promoName; }
    public String getPromoType() { return promoType; }
    public void setPromoType(String promoType) { this.promoType = promoType; }
    public Integer getUnitId() { return unitId; }
    public void setUnitId(Integer unitId) { this.unitId = unitId; }
    public Integer getPartnerId() { return partnerId; }
    public void setPartnerId(Integer partnerId) { this.partnerId = partnerId; }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime startAt) { this.startAt = startAt; }
    public LocalDateTime getEndAt() { return endAt; }
    public void setEndAt(LocalDateTime endAt) { this.endAt = endAt; }
    public Long getSyncVersion() { return syncVersion; }
    public void setSyncVersion(Long syncVersion) { this.syncVersion = syncVersion; }
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }
    public Boolean getIsCombinable() { return isCombinable; }
    public void setIsCombinable(Boolean isCombinable) { this.isCombinable = isCombinable; }
    public BigDecimal getMinTxAmount() { return minTxAmount; }
    public void setMinTxAmount(BigDecimal minTxAmount) { this.minTxAmount = minTxAmount; }
    public String getItemMatchMode() { return itemMatchMode; }
    public void setItemMatchMode(String itemMatchMode) { this.itemMatchMode = itemMatchMode; }
    public BigDecimal getTriggerQty() { return triggerQty; }
    public void setTriggerQty(BigDecimal triggerQty) { this.triggerQty = triggerQty; }
    public BigDecimal getRewardQty() { return rewardQty; }
    public void setRewardQty(BigDecimal rewardQty) { this.rewardQty = rewardQty; }
    public String getDiscountType() { return discountType; }
    public void setDiscountType(String discountType) { this.discountType = discountType; }
    public BigDecimal getDiscountValue() { return discountValue; }
    public void setDiscountValue(BigDecimal discountValue) { this.discountValue = discountValue; }
    public BigDecimal getBundlePrice() { return bundlePrice; }
    public void setBundlePrice(BigDecimal bundlePrice) { this.bundlePrice = bundlePrice; }
    public BigDecimal getMaxDiscountAmount() { return maxDiscountAmount; }
    public void setMaxDiscountAmount(BigDecimal maxDiscountAmount) { this.maxDiscountAmount = maxDiscountAmount; }
    public String getValidDays() { return validDays; }
    public void setValidDays(String validDays) { this.validDays = validDays; }
    public LocalTime getValidTimeFrom() { return validTimeFrom; }
    public void setValidTimeFrom(LocalTime validTimeFrom) { this.validTimeFrom = validTimeFrom; }
    public LocalTime getValidTimeTo() { return validTimeTo; }
    public void setValidTimeTo(LocalTime validTimeTo) { this.validTimeTo = validTimeTo; }

    public String getApprovalStatus() { return approvalStatus; }
    public void setApprovalStatus(String approvalStatus) { this.approvalStatus = approvalStatus; }

    @Transient
    public boolean getIsRequested() {
        return "REQUESTED".equals(approvalStatus) || "APPROVED".equals(approvalStatus) || "REJECTED".equals(approvalStatus);
    }

    @Transient
    public boolean getIsApproved() {
        return "APPROVED".equals(approvalStatus);
    }

    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public Long getRequestedBy() { return requestedBy; }
    public void setRequestedBy(Long requestedBy) { this.requestedBy = requestedBy; }
    public LocalDateTime getRequestedAt() { return requestedAt; }
    public void setRequestedAt(LocalDateTime requestedAt) { this.requestedAt = requestedAt; }
    public Long getApprovedBy() { return approvedBy; }
    public void setApprovedBy(Long approvedBy) { this.approvedBy = approvedBy; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
    public String getApprovalNote() { return approvalNote; }
    public void setApprovalNote(String approvalNote) { this.approvalNote = approvalNote; }

    public String getCostBearer() { return costBearer; }
    public void setCostBearer(String costBearer) { this.costBearer = costBearer; }
    public BigDecimal getCompanySharePct() { return companySharePct; }
    public void setCompanySharePct(BigDecimal companySharePct) { this.companySharePct = companySharePct; }
    public BigDecimal getPartnerSharePct() { return partnerSharePct; }
    public void setPartnerSharePct(BigDecimal partnerSharePct) { this.partnerSharePct = partnerSharePct; }
    public BigDecimal getBankSharePct() { return bankSharePct; }
    public void setBankSharePct(BigDecimal bankSharePct) { this.bankSharePct = bankSharePct; }
    public String getFundingBankNote() { return fundingBankNote; }
    public void setFundingBankNote(String fundingBankNote) { this.fundingBankNote = fundingBankNote; }

    public Boolean getIsMultiple() { return isMultiple; }
    public void setIsMultiple(Boolean isMultiple) { this.isMultiple = isMultiple; }
    public Short getMaxMultiplePerTx() { return maxMultiplePerTx; }
    public void setMaxMultiplePerTx(Short maxMultiplePerTx) { this.maxMultiplePerTx = maxMultiplePerTx; }
    public String getRewardApplyMode() { return rewardApplyMode; }
    public void setRewardApplyMode(String rewardApplyMode) { this.rewardApplyMode = rewardApplyMode; }

    public Integer getMaxUsageTotal() { return maxUsageTotal; }
    public void setMaxUsageTotal(Integer maxUsageTotal) { this.maxUsageTotal = maxUsageTotal; }
    public Integer getMaxUsagePerSite() { return maxUsagePerSite; }
    public void setMaxUsagePerSite(Integer maxUsagePerSite) { this.maxUsagePerSite = maxUsagePerSite; }
    public Integer getMaxUsagePerMember() { return maxUsagePerMember; }
    public void setMaxUsagePerMember(Integer maxUsagePerMember) { this.maxUsagePerMember = maxUsagePerMember; }
    public Integer getMaxUsagePerTx() { return maxUsagePerTx; }
    public void setMaxUsagePerTx(Integer maxUsagePerTx) { this.maxUsagePerTx = maxUsagePerTx; }

    public BigDecimal getDiscountValue2() { return discountValue2; }
    public void setDiscountValue2(BigDecimal discountValue2) { this.discountValue2 = discountValue2; }
    public String getStackMode() { return stackMode; }
    public void setStackMode(String stackMode) { this.stackMode = stackMode; }
    public String getStackGroup() { return stackGroup; }
    public void setStackGroup(String stackGroup) { this.stackGroup = stackGroup; }
    public Boolean getIsUrgent() { return isUrgent; }
    public void setIsUrgent(Boolean isUrgent) { this.isUrgent = isUrgent; }
    public String getUrgentReason() { return urgentReason; }
    public void setUrgentReason(String urgentReason) { this.urgentReason = urgentReason; }
}
