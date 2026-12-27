package pos.admin.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "sku")
public class SkuEntity {

    @Id
    @Column(name = "sku_id")
    private Long skuId;

    @Column(name = "sku_isdisabled", nullable = false)
    private Boolean skuIsdisabled = false;

    @Column(name = "sku_code", length = 100)
    private String skuCode;

    @Column(name = "sku_name", length = 255)
    private String skuName;

    @Column(name = "product_code", nullable = false, length = 100)
    private String productCode = "";

    @Column(name = "variance_code", nullable = false, length = 100)
    private String varianceCode = "";

    @Column(name = "skuopt_code", nullable = false, length = 100)
    private String skuoptCode = "";

    @Column(name = "brand_id")
    private Integer brandId;

    @Column(name = "is_consignment", nullable = false)
    private Boolean isConsignment = false;

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "origro", length = 100)
    private String origro;

    @Column(name = "orictg", length = 100)
    private String orictg;

    @Column(name = "gro_id")
    private Integer groId;

    @Column(name = "ctg_id")
    private Integer ctgId;

    @Column(name = "sea_id")
    private Short seaId;

    @Column(name = "sellprice", nullable = false, precision = 15, scale = 2)
    private BigDecimal sellprice = BigDecimal.ZERO;

    @Column(name = "disctype", nullable = false, length = 10)
    private String disctype = "NONE";

    @Column(name = "discvalue", nullable = false, precision = 15, scale = 2)
    private BigDecimal discvalue = BigDecimal.ZERO;

    @Column(name = "is_taxable", nullable = false)
    private Boolean isTaxable = true;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @Column(name = "sync_version", nullable = false)
    private Long syncVersion = 1L;

    public Long getSkuId() { return skuId; }
    public void setSkuId(Long skuId) { this.skuId = skuId; }
    public Boolean getSkuIsdisabled() { return skuIsdisabled; }
    public void setSkuIsdisabled(Boolean skuIsdisabled) { this.skuIsdisabled = skuIsdisabled; }
    public String getSkuCode() { return skuCode; }
    public void setSkuCode(String skuCode) { this.skuCode = skuCode; }
    public String getSkuName() { return skuName; }
    public void setSkuName(String skuName) { this.skuName = skuName; }
    public String getProductCode() { return productCode; }
    public void setProductCode(String productCode) { this.productCode = productCode; }
    public String getVarianceCode() { return varianceCode; }
    public void setVarianceCode(String varianceCode) { this.varianceCode = varianceCode; }
    public String getSkuoptCode() { return skuoptCode; }
    public void setSkuoptCode(String skuoptCode) { this.skuoptCode = skuoptCode; }
    public Integer getBrandId() { return brandId; }
    public void setBrandId(Integer brandId) { this.brandId = brandId; }
    public Boolean getIsConsignment() { return isConsignment; }
    public void setIsConsignment(Boolean isConsignment) { this.isConsignment = isConsignment; }
    public Integer getPartnerId() { return partnerId; }
    public void setPartnerId(Integer partnerId) { this.partnerId = partnerId; }
    public String getOrigro() { return origro; }
    public void setOrigro(String origro) { this.origro = origro; }
    public String getOrictg() { return orictg; }
    public void setOrictg(String orictg) { this.orictg = orictg; }
    public Integer getGroId() { return groId; }
    public void setGroId(Integer groId) { this.groId = groId; }
    public Integer getCtgId() { return ctgId; }
    public void setCtgId(Integer ctgId) { this.ctgId = ctgId; }
    public Short getSeaId() { return seaId; }
    public void setSeaId(Short seaId) { this.seaId = seaId; }
    public BigDecimal getSellprice() { return sellprice; }
    public void setSellprice(BigDecimal sellprice) { this.sellprice = sellprice; }
    public String getDisctype() { return disctype; }
    public void setDisctype(String disctype) { this.disctype = disctype; }
    public BigDecimal getDiscvalue() { return discvalue; }
    public void setDiscvalue(BigDecimal discvalue) { this.discvalue = discvalue; }
    public Boolean getIsTaxable() { return isTaxable; }
    public void setIsTaxable(Boolean isTaxable) { this.isTaxable = isTaxable; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Long getSyncVersion() { return syncVersion; }
    public void setSyncVersion(Long syncVersion) { this.syncVersion = syncVersion; }
}
