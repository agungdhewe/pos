package pos.api.service;

import pos.api.dto.ShiftSyncRequest;
import pos.api.dto.SkuSyncItem;
import pos.api.dto.SkuSyncResponse;
import pos.api.dto.TransactionItemDto;
import pos.api.dto.TransactionPaymentDto;
import pos.api.dto.TransactionSyncRequest;
import pos.api.dto.UserSyncItem;
import pos.api.dto.UserSyncResponse;
import pos.api.entity.SalesTxEntity;
import pos.api.entity.SalesTxItemEntity;
import pos.api.entity.SalesTxPaymentEntity;
import pos.api.entity.ShiftEntity;
import pos.api.repository.SalesTxRepository;
import pos.api.repository.ShiftRepository;
import pos.api.repository.SkuSyncRepository;
import pos.api.repository.UserSyncRepository;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SyncService {

    private static final int MAX_LIMIT = 1000;

    private final SkuSyncRepository skuSyncRepository;
    private final UserSyncRepository userSyncRepository;
    private final ShiftRepository shiftRepository;
    private final SalesTxRepository salesTxRepository;

    public SyncService(
            SkuSyncRepository skuSyncRepository,
            UserSyncRepository userSyncRepository,
            ShiftRepository shiftRepository,
            SalesTxRepository salesTxRepository
    ) {
        this.skuSyncRepository = skuSyncRepository;
        this.userSyncRepository = userSyncRepository;
        this.shiftRepository = shiftRepository;
        this.salesTxRepository = salesTxRepository;
    }

    @Transactional(readOnly = true)
    public SkuSyncResponse getDeltaSkus(int siteId, long sinceVersion, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, MAX_LIMIT));
        List<SkuSyncItem> fetched = skuSyncRepository.findDeltaSkus(siteId, sinceVersion, safeLimit + 1);
        boolean hasMore = fetched.size() > safeLimit;
        List<SkuSyncItem> items = hasMore ? fetched.subList(0, safeLimit) : fetched;
        long maxVersion = items.stream()
                .filter(Objects::nonNull)
                .mapToLong(item -> item.syncVersion())
                .max()
                .orElse(sinceVersion);
        return new SkuSyncResponse(items, maxVersion, hasMore);
    }

    @Transactional(readOnly = true)
    public UserSyncResponse getDeltaUsers(long sinceVersion, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, MAX_LIMIT));
        List<UserSyncItem> fetched = userSyncRepository.findDeltaUsers(sinceVersion, safeLimit + 1);
        boolean hasMore = fetched.size() > safeLimit;
        List<UserSyncItem> items = hasMore ? fetched.subList(0, safeLimit) : fetched;
        long maxVersion = items.stream()
                .filter(Objects::nonNull)
                .mapToLong(item -> item.syncVersion())
                .max()
                .orElse(sinceVersion);
        return new UserSyncResponse(items, maxVersion, hasMore);
    }

    @Transactional
    public boolean syncShift(ShiftSyncRequest req) {
        Long shiftId = Objects.requireNonNull(req.shiftId(), "shiftId must not be null");
        Optional<ShiftEntity> existing = shiftRepository.findById(shiftId);
        if (existing.isPresent()) {
            ShiftEntity entity = existing.get();
            if ("CLOSED".equals(req.shiftStatus()) && !"CLOSED".equals(entity.getShiftStatus())) {
                entity.setClosedAt(req.closedAt() != null ? req.closedAt().toLocalDateTime() : null);
                entity.setClosingCash(req.closingCash());
                entity.setShiftStatus(req.shiftStatus());
                shiftRepository.save(entity);
            }
            return false;
        }

        ShiftEntity entity = new ShiftEntity();
        entity.setShiftId(req.shiftId());
        entity.setSiteId(req.siteId());
        entity.setTerminalId(req.terminalId().shortValue());
        entity.setCashierId(req.cashierId());
        entity.setOpenedAt(req.openedAt().toLocalDateTime());
        entity.setClosedAt(req.closedAt() != null ? req.closedAt().toLocalDateTime() : null);
        entity.setOpeningCash(req.openingCash());
        entity.setClosingCash(req.closingCash());
        entity.setShiftStatus(req.shiftStatus());
        shiftRepository.save(entity);
        return true;
    }

    @Transactional
    public boolean syncTransaction(TransactionSyncRequest req) {
        Long txId = Objects.requireNonNull(req.txId(), "txId must not be null");
        if (salesTxRepository.existsById(txId)) {
            return false;
        }

        SalesTxEntity tx = new SalesTxEntity();
        tx.setTxId(req.txId());
        tx.setTxNumber(req.txNumber());
        tx.setSiteId(req.siteId());
        tx.setChannelId(req.channelId().shortValue());
        tx.setSiteeventId(req.siteeventId());
        tx.setTerminalId(req.terminalId().shortValue());
        tx.setShiftId(req.shiftId());
        tx.setCashierId(req.cashierId());
        tx.setSalespersonId(req.salespersonId());
        tx.setCustomerId(req.customerId());
        tx.setTxstatusId(req.txstatusId().shortValue());
        tx.setRefTxId(req.refTxId());
        tx.setTxDate(req.txDate().toLocalDateTime());
        tx.setGrossAmount(req.grossAmount());
        tx.setDiscountAmount(req.discountAmount());
        tx.setTaxAmount(req.taxAmount());
        tx.setNetAmount(req.netAmount());
        tx.setVoidReason(req.voidReason());
        tx.setApprovedBy(req.approvedBy());
        tx.setPosVersion(req.posVersion());

        for (TransactionItemDto itemDto : req.items()) {
            SalesTxItemEntity item = new SalesTxItemEntity();
            item.setTxItemId(itemDto.txItemId());
            item.setTx(tx);
            item.setSkuId(itemDto.skuId());
            item.setSkuCode(itemDto.skuCode());
            item.setSkuName(itemDto.skuName());
            item.setPartnerId(itemDto.partnerId());
            item.setQty(itemDto.qty());
            item.setOrisellprice(itemDto.orisellprice());
            item.setOridisctype(itemDto.oridisctype());
            item.setOridiscvalue(itemDto.oridiscvalue());
            item.setSellprice(itemDto.sellprice());
            item.setDisctype(itemDto.disctype());
            item.setDiscvalue(itemDto.discvalue());
            item.setPromoId(itemDto.promoId());
            item.setPromoDiscount(itemDto.promoDiscount());
            item.setIsTaxable(itemDto.isTaxable());
            item.setTaxAmount(itemDto.taxAmount());
            item.setSubtotal(itemDto.subtotal());
            tx.getItems().add(item);
        }

        for (TransactionPaymentDto payDto : req.payments()) {
            SalesTxPaymentEntity payment = new SalesTxPaymentEntity();
            payment.setTxPaymentId(payDto.txPaymentId());
            payment.setTx(tx);
            payment.setPaymentmethodId(payDto.paymentmethodId().shortValue());
            payment.setDeviceId(payDto.deviceId());
            payment.setAmount(payDto.amount());
            payment.setReferenceNo(payDto.referenceNo());
            payment.setPaidAt(payDto.paidAt().toLocalDateTime());
            tx.getPayments().add(payment);
        }

        salesTxRepository.save(tx);
        return true;
    }
}
