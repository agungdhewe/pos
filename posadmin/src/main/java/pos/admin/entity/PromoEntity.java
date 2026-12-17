package pos.admin.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "promo")
public class PromoEntity {

    @Id
    @Column(name = "promo_id")
    private Long promoId;

    @Column(name = "promo_code", nullable = false, unique = true, length = 30)
    private String promoCode;

    @Column(name = "promo_name", nullable = false, length = 100)
    private String promoName;

    @Column(name = "promo_type", nullable = false, length = 30)
    private String promoType;

    @Column(name = "start_at", nullable = false)
    private LocalDateTime startAt;

    @Column(name = "end_at", nullable = false)
    private LocalDateTime endAt;

    @Column(name = "sync_version", nullable = false)
    private Long syncVersion = 1L;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    public Long getPromoId() { return promoId; }
    public void setPromoId(Long promoId) { this.promoId = promoId; }
    public String getPromoCode() { return promoCode; }
    public void setPromoCode(String promoCode) { this.promoCode = promoCode; }
    public String getPromoName() { return promoName; }
    public void setPromoName(String promoName) { this.promoName = promoName; }
    public String getPromoType() { return promoType; }
    public void setPromoType(String promoType) { this.promoType = promoType; }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime startAt) { this.startAt = startAt; }
    public LocalDateTime getEndAt() { return endAt; }
    public void setEndAt(LocalDateTime endAt) { this.endAt = endAt; }
    public Long getSyncVersion() { return syncVersion; }
    public void setSyncVersion(Long syncVersion) { this.syncVersion = syncVersion; }
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
}
