package pos.admin.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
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
}
