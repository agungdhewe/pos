package pos.admin.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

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

    @Column(name = "unit_id", nullable = false)
    private Integer unitId;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    public Integer getSiteId() { return siteId; }
    public void setSiteId(Integer siteId) { this.siteId = siteId; }
    public String getSiteCode() { return siteCode; }
    public void setSiteCode(String siteCode) { this.siteCode = siteCode; }
    public String getSiteName() { return siteName; }
    public void setSiteName(String siteName) { this.siteName = siteName; }
    public Integer getUnitId() { return unitId; }
    public void setUnitId(Integer unitId) { this.unitId = unitId; }
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
}
