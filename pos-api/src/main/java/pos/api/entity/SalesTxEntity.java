package pos.api.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sales_tx")
public class SalesTxEntity {

    @Id
    @Column(name = "tx_id")
    private Long txId;

    @Column(name = "tx_number", nullable = false, length = 50)
    private String txNumber;

    @Column(name = "site_id", nullable = false)
    private Integer siteId;

    @Column(name = "channel_id", nullable = false)
    private Short channelId;

    @Column(name = "siteevent_id")
    private Long siteeventId;

    @Column(name = "terminal_id", nullable = false)
    private Short terminalId;

    @Column(name = "shift_id", nullable = false)
    private Long shiftId;

    @Column(name = "cashier_id", nullable = false)
    private Long cashierId;

    @Column(name = "salesperson_id")
    private Long salespersonId;

    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "txstatus_id", nullable = false)
    private Short txstatusId;

    @Column(name = "ref_tx_id")
    private Long refTxId;

    @Column(name = "tx_date", nullable = false)
    private LocalDateTime txDate;

    @Column(name = "gross_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal grossAmount;

    @Column(name = "discount_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal discountAmount;

    @Column(name = "tax_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxAmount;

    @Column(name = "net_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal netAmount;

    @Column(name = "void_reason", length = 255)
    private String voidReason;

    @Column(name = "approved_by")
    private Long approvedBy;

    @Column(name = "pos_version", nullable = false, length = 16)
    private String posVersion;

    @OneToMany(mappedBy = "tx", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SalesTxItemEntity> items = new ArrayList<>();

    @OneToMany(mappedBy = "tx", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SalesTxPaymentEntity> payments = new ArrayList<>();

    public Long getTxId() { return txId; }
    public void setTxId(Long txId) { this.txId = txId; }
    public String getTxNumber() { return txNumber; }
    public void setTxNumber(String txNumber) { this.txNumber = txNumber; }
    public Integer getSiteId() { return siteId; }
    public void setSiteId(Integer siteId) { this.siteId = siteId; }
    public Short getChannelId() { return channelId; }
    public void setChannelId(Short channelId) { this.channelId = channelId; }
    public Long getSiteeventId() { return siteeventId; }
    public void setSiteeventId(Long siteeventId) { this.siteeventId = siteeventId; }
    public Short getTerminalId() { return terminalId; }
    public void setTerminalId(Short terminalId) { this.terminalId = terminalId; }
    public Long getShiftId() { return shiftId; }
    public void setShiftId(Long shiftId) { this.shiftId = shiftId; }
    public Long getCashierId() { return cashierId; }
    public void setCashierId(Long cashierId) { this.cashierId = cashierId; }
    public Long getSalespersonId() { return salespersonId; }
    public void setSalespersonId(Long salespersonId) { this.salespersonId = salespersonId; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Short getTxstatusId() { return txstatusId; }
    public void setTxstatusId(Short txstatusId) { this.txstatusId = txstatusId; }
    public Long getRefTxId() { return refTxId; }
    public void setRefTxId(Long refTxId) { this.refTxId = refTxId; }
    public LocalDateTime getTxDate() { return txDate; }
    public void setTxDate(LocalDateTime txDate) { this.txDate = txDate; }
    public BigDecimal getGrossAmount() { return grossAmount; }
    public void setGrossAmount(BigDecimal grossAmount) { this.grossAmount = grossAmount; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }
    public BigDecimal getNetAmount() { return netAmount; }
    public void setNetAmount(BigDecimal netAmount) { this.netAmount = netAmount; }
    public String getVoidReason() { return voidReason; }
    public void setVoidReason(String voidReason) { this.voidReason = voidReason; }
    public Long getApprovedBy() { return approvedBy; }
    public void setApprovedBy(Long approvedBy) { this.approvedBy = approvedBy; }
    public String getPosVersion() { return posVersion; }
    public void setPosVersion(String posVersion) { this.posVersion = posVersion; }
    public List<SalesTxItemEntity> getItems() { return items; }
    public void setItems(List<SalesTxItemEntity> items) { this.items = items; }
    public List<SalesTxPaymentEntity> getPayments() { return payments; }
    public void setPayments(List<SalesTxPaymentEntity> payments) { this.payments = payments; }
}
