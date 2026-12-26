package pos.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "sales_tx_item")
public class SalesTxItemEntity {

    @Id
    @Column(name = "tx_item_id")
    private Long txItemId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tx_id", nullable = false)
    private SalesTxEntity tx;

    @Column(name = "sku_id", nullable = false)
    private Long skuId;

    @Column(name = "sku_code", nullable = false, length = 100)
    private String skuCode;

    @Column(name = "sku_name", nullable = false, length = 255)
    private String skuName;

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "qty", nullable = false, precision = 12, scale = 3)
    private BigDecimal qty;

    @Column(name = "orisellprice", nullable = false, precision = 15, scale = 2)
    private BigDecimal orisellprice;

    @Column(name = "oridisctype", nullable = false, length = 10)
    private String oridisctype;

    @Column(name = "oridiscvalue", nullable = false, precision = 15, scale = 2)
    private BigDecimal oridiscvalue;

    @Column(name = "sellprice", nullable = false, precision = 15, scale = 2)
    private BigDecimal sellprice;

    @Column(name = "disctype", nullable = false, length = 10)
    private String disctype;

    @Column(name = "discvalue", nullable = false, precision = 15, scale = 2)
    private BigDecimal discvalue;

    @Column(name = "promo_id")
    private Long promoId;

    @Column(name = "promo_discount", nullable = false, precision = 15, scale = 2)
    private BigDecimal promoDiscount;

    @Column(name = "is_taxable", nullable = false)
    private Boolean isTaxable;

    @Column(name = "tax_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxAmount;

    @Column(name = "subtotal", nullable = false, precision = 15, scale = 2)
    private BigDecimal subtotal;

    public Long getTxItemId() { return txItemId; }
    public void setTxItemId(Long txItemId) { this.txItemId = txItemId; }
    public SalesTxEntity getTx() { return tx; }
    public void setTx(SalesTxEntity tx) { this.tx = tx; }
    public Long getSkuId() { return skuId; }
    public void setSkuId(Long skuId) { this.skuId = skuId; }
    public String getSkuCode() { return skuCode; }
    public void setSkuCode(String skuCode) { this.skuCode = skuCode; }
    public String getSkuName() { return skuName; }
    public void setSkuName(String skuName) { this.skuName = skuName; }
    public Integer getPartnerId() { return partnerId; }
    public void setPartnerId(Integer partnerId) { this.partnerId = partnerId; }
    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }
    public BigDecimal getOrisellprice() { return orisellprice; }
    public void setOrisellprice(BigDecimal orisellprice) { this.orisellprice = orisellprice; }
    public String getOridisctype() { return oridisctype; }
    public void setOridisctype(String oridisctype) { this.oridisctype = oridisctype; }
    public BigDecimal getOridiscvalue() { return oridiscvalue; }
    public void setOridiscvalue(BigDecimal oridiscvalue) { this.oridiscvalue = oridiscvalue; }
    public BigDecimal getSellprice() { return sellprice; }
    public void setSellprice(BigDecimal sellprice) { this.sellprice = sellprice; }
    public String getDisctype() { return disctype; }
    public void setDisctype(String disctype) { this.disctype = disctype; }
    public BigDecimal getDiscvalue() { return discvalue; }
    public void setDiscvalue(BigDecimal discvalue) { this.discvalue = discvalue; }
    public Long getPromoId() { return promoId; }
    public void setPromoId(Long promoId) { this.promoId = promoId; }
    public BigDecimal getPromoDiscount() { return promoDiscount; }
    public void setPromoDiscount(BigDecimal promoDiscount) { this.promoDiscount = promoDiscount; }
    public Boolean getIsTaxable() { return isTaxable; }
    public void setIsTaxable(Boolean isTaxable) { this.isTaxable = isTaxable; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }
    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }
}
