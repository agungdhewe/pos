package pos.admin.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "site")
public class SiteEntity {

    @Id
    @Column(name = "site_id")
    private Integer siteId;

    @Column(name = "site_code", nullable = false, unique = true, length = 20)
    private String siteCode;

    @Column(name = "site_name", nullable = false, length = 100)
    private String siteName;

    @Column(name = "sitetype_id", nullable = false)
    private Short sitetypeId = 1;

    @Column(name = "sitegrade_id", nullable = false)
    private Short sitegradeId = 1;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @Column(name = "sync_version", nullable = false)
    private Long syncVersion = 1L;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    public Integer getSiteId() { return siteId; }
    public void setSiteId(Integer siteId) { this.siteId = siteId; }
    public String getSiteCode() { return siteCode; }
    public void setSiteCode(String siteCode) { this.siteCode = siteCode; }
    public String getSiteName() { return siteName; }
    public void setSiteName(String siteName) { this.siteName = siteName; }
    public Short getSitetypeId() { return sitetypeId; }
    public void setSitetypeId(Short sitetypeId) { this.sitetypeId = sitetypeId; }
    public Short getSitegradeId() { return sitegradeId; }
    public void setSitegradeId(Short sitegradeId) { this.sitegradeId = sitegradeId; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Long getSyncVersion() { return syncVersion; }
    public void setSyncVersion(Long syncVersion) { this.syncVersion = syncVersion; }
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
}
