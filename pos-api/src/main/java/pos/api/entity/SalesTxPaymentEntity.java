package pos.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "sales_tx_payment")
public class SalesTxPaymentEntity {

    @Id
    @Column(name = "tx_payment_id")
    private Long txPaymentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tx_id", nullable = false)
    private SalesTxEntity tx;

    @Column(name = "paymentmethod_id", nullable = false)
    private Short paymentmethodId;

    @Column(name = "device_id")
    private Integer deviceId;

    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "reference_no", length = 100)
    private String referenceNo;

    @Column(name = "paid_at", nullable = false)
    private LocalDateTime paidAt;

    public Long getTxPaymentId() { return txPaymentId; }
    public void setTxPaymentId(Long txPaymentId) { this.txPaymentId = txPaymentId; }
    public SalesTxEntity getTx() { return tx; }
    public void setTx(SalesTxEntity tx) { this.tx = tx; }
    public Short getPaymentmethodId() { return paymentmethodId; }
    public void setPaymentmethodId(Short paymentmethodId) { this.paymentmethodId = paymentmethodId; }
    public Integer getDeviceId() { return deviceId; }
    public void setDeviceId(Integer deviceId) { this.deviceId = deviceId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getReferenceNo() { return referenceNo; }
    public void setReferenceNo(String referenceNo) { this.referenceNo = referenceNo; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
}
