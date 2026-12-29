import { refreshPromoBrandFilterDropdown } from '../core/cache.js';
import { DAY_LABELS } from '../core/config.js';
import { buildUnitSelectOptions, formatCell, formatNumberComma, formatValidDays, populatePartnerSelectEl } from '../core/format.js';
import { openEditFromDetail } from '../core/crud.js';
import { registerMenu } from '../core/registry.js';
import { canEditTab, loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';
import { renderDetailFooterActions, setBusyCursor, showActionConfirmDialog, showNotice } from '../core/ui.js';

const TYPE_HINTS = {
    ITEM_DISC: 'Pilih daftar SKU, Brand, atau Kategori yang mendapatkan potongan harga item (Peran: TRIGGER).',
    TX_DISC: 'Promo diskon transaksi berdasarkan minimum belanja. Tambahkan item TRIGGER hanya jika ingin membatasi produk tertentu.',
    BUY_X_GET_Y: 'Centang daftar produk syarat sebagai TRIGGER, lalu centang daftar produk hadiah/tebus sebagai REWARD. Atur Total Qty Trigger & Total Qty Reward pada bagian Skema.',
    BUNDLE: 'Untuk Member Bundling (mis. SKU A..G beli min. 3 dapat harga paket/diskon), pilih Mode MIX_MATCH, isi Total Qty Trigger = 3 (Reward = 0), lalu centang SKU A..G sebagai TRIGGER. Untuk 3 Trigger dapat 2 Reward, isi Trigger = 3, Reward = 2, lalu centang SKU Trigger & SKU Reward.'
};

let activeFormState = null;

function formatPromoCell(col, val, row) {
    if (col === 'promoInfo' && row) {
        const sites = Array.isArray(row.sites) ? row.sites : [];
        const maxShow = 3;
        const shownSites = sites.slice(0, maxShow);
        const extraSites = sites.slice(maxShow);
        const fallbackSiteLabel = (row.siteCount ?? 0) > 0 ? `${row.siteCount} Site` : 'Semua Site';
        return renderTemplate('promoitem', 'col-promoInfo', {
            promoId: row.promoId,
            promoCode: row.promoCode || '-',
            promoName: row.promoName || '-',
            partnerName: row.partnerId ? (row.partnerName || `#${row.partnerId}`) : '',
            unitCode: row.unitId ? (row.unitCode || `Unit ${row.unitId}`) : '',
            unitName: row.unitName || '',
            hasSites: sites.length > 0,
            siteBadgesHtml: renderList('promoitem', 'col-site-badge', shownSites, s => ({
                siteCode: s.siteCode || `#${s.siteId}`,
                siteName: s.siteName || ''
            })),
            extraSitesCount: extraSites.length,
            extraSitesTitle: extraSites.map(s => `${s.siteCode} - ${s.siteName}`).join(', '),
            fallbackSiteLabel
        });
    }
    if (col === 'promoType') {
        const colorMap = { ITEM_DISC: 'primary', TX_DISC: 'info', BUY_X_GET_Y: 'warning', BUNDLE: 'dark' };
        return renderTemplate('promoitem', 'col-promoType', {
            color: colorMap[val] || 'secondary',
            label: val ?? '-'
        });
    }
    if (col === 'promoScope' && row) {
        let hasModeBadge = false;
        let modeBadgeClass = '';
        let modeBadgeTitle = '';
        let modeBadgeText = '';
        if ((row.itemCount ?? 0) > 0) {
            const tQty = Number(row.triggerQty ?? 1);
            const rQty = Number(row.rewardQty ?? 0);
            if (row.itemMatchMode === 'ALL_REQUIRED') {
                hasModeBadge = true;
                modeBadgeClass = 'bg-secondary-subtle text-secondary-emphasis border border-secondary-subtle';
                modeBadgeTitle = 'Wajib beli seluruh komponen item';
                modeBadgeText = 'Wajib Semua';
            } else if (rQty > 0) {
                hasModeBadge = true;
                modeBadgeClass = 'bg-primary-subtle text-primary-emphasis border border-primary-subtle';
                modeBadgeTitle = `Mix & Match: ${tQty} Trigger -> ${rQty} Reward`;
                modeBadgeText = `Mix ${tQty}→${rQty}`;
            } else if (tQty > 1) {
                hasModeBadge = true;
                modeBadgeClass = 'bg-primary-subtle text-primary-emphasis border border-primary-subtle';
                modeBadgeTitle = `Mix & Match minimal beli ${tQty} item`;
                modeBadgeText = `Mix ≥${tQty}`;
            }
        }
        return renderTemplate('promoitem', 'col-promoScope', {
            hasModeBadge,
            modeBadgeClass,
            modeBadgeTitle,
            modeBadgeText,
            itemCount: row.itemCount ?? 0,
            siteLabel: (row.siteCount ?? 0) > 0 ? `${row.siteCount} Site` : 'Semua Site',
            tierCount: row.tierCount ?? 0
        });
    }
    if (col === 'promoTypeScope' && row) {
        return renderTemplate('promoitem', 'col-promoTypeScope', {
            typeHtml: formatPromoCell('promoType', row.promoType, row),
            scopeHtml: formatPromoCell('promoScope', null, row)
        });
    }
    if (col === 'promoBenefit' && row) {
        const isBundle = row.discountType === 'BUNDLE_PRICE' || (row.promoType === 'BUNDLE' && row.bundlePrice != null && Number(row.bundlePrice) > 0);
        const isSpecialPrice = !isBundle && row.discountType === 'SPECIAL_PRICE';
        const isRate = !isBundle && !isSpecialPrice && row.discountType === 'RATE';
        const isValue = !isBundle && !isSpecialPrice && !isRate && row.discountType === 'VALUE';
        const isFreeItem = !isBundle && !isSpecialPrice && !isRate && !isValue && row.discountType === 'FREE_ITEM';
        return renderTemplate('promoitem', 'col-promoBenefit', {
            isBundle,
            bundlePriceText: formatNumberComma(row.bundlePrice),
            isSpecialPrice,
            discountValueText: formatNumberComma(row.discountValue),
            isRate,
            discountValueNum: Number(row.discountValue ?? 0),
            hasDisc2: Number(row.discountValue2 ?? 0) > 0,
            discountValue2Num: Number(row.discountValue2 ?? 0),
            hasMaxCap: row.maxDiscountAmount != null,
            maxDiscountText: formatNumberComma(row.maxDiscountAmount),
            isValue,
            isFreeItem,
            freeItemQty: Number(row.discountValue ?? 1)
        });
    }
    if (col === 'scheduleStatus') {
        const st = String(val || row?.scheduleStatus || '').toUpperCase();
        return renderTemplate('promoitem', 'col-scheduleStatus', {
            isRunning: st === 'RUNNING',
            isNotRunning: st === 'NOT_RUNNING',
            isPending: st === 'PENDING',
            isFinish: st === 'FINISH',
            rawStatus: val ?? '-'
        });
    }
    if (col === 'approvalStatus') {
        const st = String(val || row?.approvalStatus || 'DRAFT').toUpperCase();
        const cfgMap = {
            DRAFT: { badgeClass: 'bg-secondary-subtle text-secondary-emphasis border border-secondary-subtle', iconClass: '' },
            REQUESTED: { badgeClass: 'bg-info-subtle text-info-emphasis border border-info-subtle', iconClass: 'bi-send' },
            RETURNED: { badgeClass: 'bg-warning-subtle text-warning-emphasis border border-warning-subtle', iconClass: 'bi-arrow-return-left' },
            APPROVED: { badgeClass: 'text-bg-success', iconClass: 'bi-check-circle' },
            REJECTED: { badgeClass: 'text-bg-danger', iconClass: 'bi-x-circle' }
        };
        const cfg = cfgMap[st] || { badgeClass: 'text-bg-secondary', iconClass: '' };
        return renderTemplate('promoitem', 'col-approvalStatus', {
            badgeClass: cfg.badgeClass,
            iconClass: cfg.iconClass,
            status: st
        });
    }
    if (col === 'promoPeriod' && row) {
        return renderTemplate('promoitem', 'col-promoPeriod', {
            startText: row.startAt ? row.startAt.replace('T', ' ').slice(0, 16) : '-',
            endText: row.endAt ? row.endAt.replace('T', ' ').slice(0, 16) : '-'
        });
    }
    if (col === 'promoSchedulePeriod' && row) {
        return renderTemplate('promoitem', 'col-promoSchedulePeriod', {
            scheduleHtml: formatPromoCell('scheduleStatus', row.scheduleStatus, row),
            approvalHtml: formatPromoCell('approvalStatus', row.approvalStatus, row),
            isUrgent: Boolean(row.isUrgent),
            periodHtml: formatPromoCell('promoPeriod', null, row)
        });
    }
    if (col === 'priority' && row && row.promoCode !== undefined) {
        return renderTemplate('promoitem', 'col-priority', {
            priorityVal: val ?? 100,
            isCombinable: Boolean(row.isCombinable)
        });
    }
    return undefined;
}

function destroyPromoRangePicker() {
    if (activeFormState?.fpInstance) {
        activeFormState.fpInstance.destroy();
        activeFormState.fpInstance = null;
    }
}

function formatYmd(dateObj) {
    const y = dateObj.getFullYear();
    const m = String(dateObj.getMonth() + 1).padStart(2, '0');
    const d = String(dateObj.getDate()).padStart(2, '0');
    return `${y}-${m}-${d}`;
}

async function getPromoTargetOptions(forceRefresh = false) {
    if (!forceRefresh && state.cachedPromoTargetOptions) return state.cachedPromoTargetOptions;
    const res = await fetch('/api/admin/promoitems/target-options');
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    state.cachedPromoTargetOptions = await res.json();
    return state.cachedPromoTargetOptions;
}

function describeAllBrandsScope(unitId, partnerId) {
    if (unitId && partnerId) return 'Semua Brand milik Partner terpilih pada Unit ini';
    if (partnerId) return 'Semua Brand milik Partner terpilih (Lintas Unit)';
    if (unitId) return 'Semua Brand pada Unit Bisnis terpilih';
    return 'Semua Brand (Tanpa Batasan Unit & Partner)';
}

function describeItemMatchSummary(p) {
    const mode = String(p?.itemMatchMode || 'MIX_MATCH').toUpperCase();
    const tQty = Number(p?.triggerQty ?? 1);
    const rQty = Number(p?.rewardQty ?? 0);
    if (mode === 'ALL_REQUIRED') {
        return rQty > 0
            ? `Wajib Semua Komponen Trigger → Dapat ${rQty.toLocaleString('id-ID')} Qty Reward`
            : 'Wajib Beli Seluruh Komponen Daftar Item (Paket Set)';
    }
    if (rQty > 0) {
        return `Mix & Match: Min. ${tQty.toLocaleString('id-ID')} Qty Trigger → Dapat ${rQty.toLocaleString('id-ID')} Qty Reward`;
    }
    return `Mix & Match: Min. ${tQty.toLocaleString('id-ID')} Qty dari Daftar Item`;
}

export async function showPromoDetail(row) {
    const modalEl = document.getElementById('skuDetailModal');
    const titleEl = document.getElementById('skuDetailTitle');
    const bodyEl = document.getElementById('skuDetailBody');
    titleEl.textContent = `Detail Promo — ${row.promoCode}`;
    bodyEl.innerHTML = renderTemplate('promoitem', 'detail-loading', {});
    renderDetailFooterActions([]);
    bootstrap.Modal.getOrCreateInstance(modalEl).show();

    setBusyCursor(true);
    try {
        const res = await fetch(`/api/admin/promoitems/${row.promoId}/details`);
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const detail = await res.json();
        const p = detail.promo || row;
        const brands = detail.brands || row.brands || [];
        const sites = detail.sites || [];
        const items = detail.items || [];
        const tiers = detail.tiers || [];
        const payments = detail.payments || [];
        const channels = detail.channels || [];
        const scheduleStatus = detail.scheduleStatus || row.scheduleStatus || 'RUNNING';

        const unitObj = p.unitId ? state.allUnitsCache.find(u => Number(u.unitId) === Number(p.unitId)) : null;
        const partnerObj = p.partnerId ? state.allPartnersCache.find(pr => Number(pr.partnerId) === Number(p.partnerId)) : null;

        const unitText = p.unitId
            ? (unitObj ? `${unitObj.unitCode} — ${unitObj.unitName}` : `Unit #${p.unitId}`)
            : 'Semua Unit Bisnis';
        const partnerText = p.partnerId
            ? (partnerObj ? `${partnerObj.partnerName} (#${partnerObj.partnerId})` : `Partner #${p.partnerId}`)
            : 'Semua (Reguler & Consignment)';

        const brandBadgesHtml = brands.length > 0
            ? renderList('promoitem', 'detail-brand-badge', brands, b => ({
                brandCode: b.brandCode,
                brandName: b.brandName
            }))
            : renderTemplate('promoitem', 'detail-brand-all', {
                allBrandsText: describeAllBrandsScope(p.unitId, p.partnerId)
            });

        const startDate = p.startAt ? p.startAt.slice(0, 10) : '-';
        const endDate = p.endAt ? p.endAt.slice(0, 10) : '-';
        const timeWindowText = (p.validTimeFrom || p.validTimeTo)
            ? `${(p.validTimeFrom || '00:00').slice(0, 5)} - ${(p.validTimeTo || '23:59').slice(0, 5)}`
            : 'Sepanjang Hari';

        const detailItemRowsHtml = renderList(
            'promoitem',
            'item-row',
            items,
            (it, idx) => ({
                idx,
                targetType: it.targetType,
                targetCode: it.targetCode,
                targetLabel: it.targetLabel || it.targetCode,
                itemRole: it.itemRole,
                isReward: it.itemRole === 'REWARD',
                minQtyText: Number(it.minQty).toLocaleString('id-ID'),
                showAction: false
            }),
            'item-empty',
            { colSpan: 5 }
        );

        const detailSitesHtml = sites.length > 0
            ? renderList('promoitem', 'detail-site-item', sites, s => ({
                siteCode: s.siteCode,
                siteName: s.siteName
            }))
            : renderTemplate('promoitem', 'detail-site-all', {});

        const detailTierRowsHtml = renderList(
            'promoitem',
            'tier-row',
            tiers,
            (tr, idx) => ({
                idx,
                minQtyText: Number(tr.minQty).toLocaleString('id-ID'),
                minAmountText: formatNumberComma(tr.minAmount ?? 0),
                customerTier: tr.customerTier,
                discountType: tr.discountType,
                discountValueText: tr.discountType === 'RATE'
                    ? `${Number(tr.discountValue)}%`
                    : `Rp ${formatNumberComma(tr.discountValue)}`,
                showAction: false
            }),
            'tier-empty',
            { colSpan: 5 }
        );

        const detailPaymentsHtml = payments.length > 0
            ? renderList('promoitem', 'detail-payment-item', payments, py => ({
                paymentMethodLabel: `${py.paymentMethodCode} — ${py.paymentMethodName}`
            }))
            : renderTemplate('promoitem', 'detail-payment-all', {});

        const detailChannelsHtml = channels.length > 0
            ? renderList('promoitem', 'detail-channel-item', channels, ch => ({
                channelCode: ch.channelCode,
                channelName: ch.channelName
            }))
            : renderTemplate('promoitem', 'detail-channel-all', {});

        const bearer = String(p.costBearer || 'COMPANY').toUpperCase();
        const costSharingSummaryText = `${bearer} (Co ${Number(p.companySharePct ?? 100)}% / Prt ${Number(p.partnerSharePct ?? 0)}% / Bank ${Number(p.bankSharePct ?? 0)}%)`
            + (p.fundingBankNote ? ` • ${p.fundingBankNote}` : '');
        const multipleRewardSummaryText = (p.isMultiple ? `Kelipatan${p.maxMultiplePerTx ? ' maks ' + p.maxMultiplePerTx + 'x' : ''}` : 'Sekali/tx')
            + ` • ${p.rewardApplyMode || 'CHEAPEST'}`;
        const quotaParts = [];
        if (p.maxUsageTotal) quotaParts.push(`Total: ${p.maxUsageTotal}`);
        if (p.maxUsagePerSite) quotaParts.push(`Site: ${p.maxUsagePerSite}`);
        if (p.maxUsagePerMember) quotaParts.push(`Member: ${p.maxUsagePerMember}`);
        if (p.maxUsagePerTx) quotaParts.push(`Tx: ${p.maxUsagePerTx}`);
        const quotaSummaryText = quotaParts.length ? quotaParts.join(' • ') : 'Tak Terbatas';
        const stackSummaryText = `${p.stackMode || 'EXCLUSIVE'}${p.stackGroup ? ' (' + p.stackGroup + ')' : ''}`;
        const workflowInfoText = [
            detail.requestedByName ? `Req: ${detail.requestedByName}` : null,
            detail.approvedByName ? `App: ${detail.approvedByName}` : null
        ].filter(Boolean).join(' • ') || 'Belum diajukan';

        bodyEl.innerHTML = renderTemplate('promoitem', 'detail', {
            promoId: p.promoId,
            promoCode: p.promoCode,
            promoName: p.promoName,
            scheduleBadge: formatPromoCell('scheduleStatus', scheduleStatus, { scheduleStatus }),
            approvalBadge: formatPromoCell('approvalStatus', p.approvalStatus, p),
            statusBadge: formatCell('isActive', p.isActive, p),
            promoTypeBadge: formatPromoCell('promoType', p.promoType, p),
            promoBenefitBadge: formatPromoCell('promoBenefit', null, p),
            periodText: `${startDate} s/d ${endDate}`,
            validDaysText: formatValidDays(p.validDays),
            timeWindowText,
            unitText,
            partnerText,
            brandCountLabel: brands.length > 0 ? `${brands.length} Brand Terpilih` : 'Semua Brand Sesuai Filter',
            brandBadgesHtml,
            minTxAmountText: formatNumberComma(p.minTxAmount),
            maxDiscountText: p.maxDiscountAmount != null ? `Rp ${formatNumberComma(p.maxDiscountAmount)}` : 'Tanpa Batas',
            itemMatchSummaryText: describeItemMatchSummary(p),
            priority: p.priority ?? 100,
            stackSummaryText,
            costSharingSummaryText,
            multipleRewardSummaryText,
            quotaSummaryText,
            workflowInfoText,
            hasApprovalNote: Boolean(p.approvalNote),
            approvalNote: p.approvalNote || '',
            isUrgent: Boolean(p.isUrgent),
            urgentReason: p.urgentReason || '',
            itemCount: items.length,
            detailItemRowsHtml,
            siteScopeBadgeText: sites.length > 0 ? `${sites.length} Site` : 'Semua Site',
            detailSitesHtml,
            tierCount: tiers.length,
            detailTierRowsHtml,
            paymentScopeBadgeText: payments.length > 0 ? `${payments.length} Aturan` : 'Semua',
            detailPaymentsHtml,
            channelScopeBadgeText: channels.length > 0 ? `${channels.length} Channel` : 'Semua',
            detailChannelsHtml
        });

        const st = String(p.approvalStatus || 'DRAFT').toUpperCase();
        const editable = canEditTab('promoitem');
        const unlocked = st === 'DRAFT' || st === 'RETURNED';
        const role = String(state.userRoleCode || '').toUpperCase();
        const isApprover = ['ADMIN', 'MANAGER', 'MANAGER-UNIT'].includes(role);

        const runDetailWorkflow = async (endpoint, bodyObj, successMsg, triggerBtn) => {
            if (triggerBtn && triggerBtn.dataset.busy === '1') return;
            const footerBtns = Array.from(document.querySelectorAll('#skuDetailFooter button'));
            footerBtns.forEach(b => {
                b.dataset.busy = '1';
                b.disabled = true;
            });
            setBusyCursor(true);
            try {
                const actionRes = await fetch(`/api/admin/promoitems/${p.promoId}/${endpoint}`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: bodyObj ? JSON.stringify(bodyObj) : null
                });
                if (!actionRes.ok) {
                    showNotice(await actionRes.text() || `HTTP ${actionRes.status}`, 'danger');
                    return;
                }
                bootstrap.Modal.getOrCreateInstance(modalEl).hide();
                showNotice(successMsg, 'success');
                await loadTab('promoitem');
            } finally {
                setBusyCursor(false);
                footerBtns.forEach(b => {
                    delete b.dataset.busy;
                    b.disabled = false;
                });
            }
        };

        const footerActions = [];
        if (editable && unlocked) {
            footerActions.push({
                label: 'Edit',
                icon: 'bi-pencil',
                btnClass: 'btn-primary',
                title: 'Edit Promo, Item, Site & Rules',
                onClick: btn => openEditFromDetail('promoitem', p, btn, () => showPromoDetail(row))
            });
            footerActions.push({
                label: 'Ajukan Approval',
                icon: 'bi-send',
                btnClass: 'btn-outline-primary',
                title: 'Ajukan Promo untuk Approval',
                onClick: btn => runDetailWorkflow('request', null, 'Promo diajukan untuk approval.', btn)
            });
        }
        if (st === 'REQUESTED' && isApprover) {
            footerActions.push({
                label: 'Approve',
                icon: 'bi-check-lg',
                btnClass: 'btn-success',
                title: 'Setujui Promo',
                onClick: async btn => {
                    const { confirmed } = await showActionConfirmDialog({
                        title: 'Konfirmasi Approve Promo',
                        itemLabel: `${p.promoCode} — ${p.promoName}`,
                        message: 'Apakah Anda yakin ingin menyetujui (Approve) promo ini?',
                        subNote: 'Promo yang disetujui akan aktif sesuai jadwal yang telah ditetapkan.',
                        confirmText: 'Ya, Setujui',
                        confirmBtnClass: 'btn-success',
                        iconClass: 'bi-check-circle-fill text-success',
                        confirmIconClass: 'bi-check-lg'
                    });
                    if (!confirmed) return;
                    await runDetailWorkflow('approve', { note: '' }, 'Promo disetujui (APPROVED).', btn);
                }
            });
            footerActions.push({
                label: 'Return',
                icon: 'bi-arrow-return-left',
                btnClass: 'btn-outline-warning',
                title: 'Kembalikan untuk Revisi',
                onClick: async btn => {
                    const { confirmed, reason } = await showActionConfirmDialog({
                        title: 'Konfirmasi Return Promo',
                        itemLabel: `${p.promoCode} — ${p.promoName}`,
                        message: 'Kembalikan promo ini ke pembuat untuk revisi?',
                        confirmText: 'Ya, Kembalikan',
                        confirmBtnClass: 'btn-warning',
                        iconClass: 'bi-arrow-return-left text-warning',
                        confirmIconClass: 'bi-arrow-return-left',
                        showReasonInput: true,
                        reasonLabel: 'Alasan Pengembalian (Return)',
                        reasonPlaceholder: 'Masukkan alasan pengembalian (Return) promo...',
                        reasonRequired: true
                    });
                    if (!confirmed) return;
                    await runDetailWorkflow('return', { note: reason }, 'Promo dikembalikan untuk revisi (RETURNED).', btn);
                }
            });
            footerActions.push({
                label: 'Reject',
                icon: 'bi-x-lg',
                btnClass: 'btn-outline-danger',
                title: 'Tolak Final Promo',
                onClick: async btn => {
                    const { confirmed, reason } = await showActionConfirmDialog({
                        title: 'Konfirmasi Reject Promo',
                        itemLabel: `${p.promoCode} — ${p.promoName}`,
                        message: 'Apakah Anda yakin ingin menolak final (Reject) promo ini?',
                        subNote: 'Tindakan ini bersifat final dan promo tidak dapat diajukan ulang.',
                        confirmText: 'Ya, Tolak Final',
                        confirmBtnClass: 'btn-danger',
                        iconClass: 'bi-x-octagon-fill text-danger',
                        confirmIconClass: 'bi-x-lg',
                        showReasonInput: true,
                        reasonLabel: 'Alasan Penolakan Final (Reject)',
                        reasonPlaceholder: 'Masukkan alasan penolakan final (Reject) promo...',
                        reasonRequired: true
                    });
                    if (!confirmed) return;
                    await runDetailWorkflow('reject', { note: reason }, 'Promo ditolak final (REJECTED).', btn);
                }
            });
        }
        if (editable) {
            footerActions.push({
                label: 'Duplikasi',
                icon: 'bi-copy',
                btnClass: 'btn-outline-secondary',
                title: 'Duplikasi ke Draft Baru',
                onClick: btn => runDetailWorkflow('clone', {}, 'Promo berhasil diduplikasi ke Draft baru.', btn)
            });
        }
        renderDetailFooterActions(footerActions);
    } catch (err) {
        bodyEl.textContent = `Gagal memuat detail promo: ${err.message}`;
    } finally {
        setBusyCursor(false);
    }
}

registerMenu('promoitem', {
    title: 'Promo Item',
    url: '/api/admin/promoitems',
    cols: ['rowNumber', 'promoInfo', 'promoTypeScope', 'promoBenefit', 'promoSchedulePeriod', 'priority', 'isActive'],
    editable: true,
    paginatedLabel: 'Promo Item',
    filterBarId: 'promoFilterBar',
    idField: 'promoId',
    modalTitle: 'Promo Item',
    xlModal: true,
    canDeleteInModal(row) {
        const st = String(row?.approvalStatus || 'DRAFT').toUpperCase();
        return st === 'DRAFT' || st === 'RETURNED';
    },
    formatCell(col, val, row) {
        return formatPromoCell(col, val, row);
    },
    rowClass(row) {
        const isFinished = String(row?.scheduleStatus || '').toUpperCase() === 'FINISH';
        const isInactive = row?.isActive === false;
        return (isFinished || isInactive) ? 'promo-row-finished' : '';
    },
    buildParams(params) {
        const q = document.getElementById('promoSearch')?.value.trim() || '';
        const unitId = document.getElementById('promoUnitFilter')?.value || '';
        const partnerId = document.getElementById('promoPartnerFilter')?.value || '';
        const brandId = document.getElementById('promoBrandFilter')?.value || '';
        const promoType = document.getElementById('promoTypeFilter')?.value || '';
        const scheduleStatus = document.getElementById('promoScheduleFilter')?.value || '';
        const approvalStatus = document.getElementById('promoApprovalFilter')?.value || '';
        const isActive = document.getElementById('promoActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (unitId) params.set('unitId', unitId);
        if (partnerId) params.set('partnerId', partnerId);
        if (brandId) params.set('brandId', brandId);
        if (promoType) params.set('promoType', promoType);
        if (scheduleStatus) params.set('scheduleStatus', scheduleStatus);
        if (approvalStatus) params.set('approvalStatus', approvalStatus);
        if (isActive !== '') params.set('isActive', isActive);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-promo-link').forEach(link => {
            link.addEventListener('click', (ev) => {
                ev.preventDefault();
                const row = rows.find(r => String(r.promoId) === String(link.dataset.promoId));
                if (row) showPromoDetail(row);
            });
        });
    },
    async renderForm(body, row, isEdit) {
        destroyPromoRangePicker();
        body.textContent = 'Memuat konfigurasi promo...';

        let detail = null;
        const options = await getPromoTargetOptions(true);
        if (isEdit && row?.promoId) {
            const res = await fetch(`/api/admin/promoitems/${row.promoId}/details`);
            if (res.ok) {
                detail = await res.json();
            }
        }
        const p = detail?.promo || row || null;
        activeFormState = {
            fpInstance: null,
            startDateStr: p?.startAt ? p.startAt.slice(0, 10) : '2026-01-01',
            endDateStr: p?.endAt ? p.endAt.slice(0, 10) : '2026-12-31',
            checkedSkuCodes: new Set(),
            selectedSiteIds: new Set((detail?.sites || []).map(s => Number(s.siteId))),
            draftItems: (detail?.items || []).map(it => ({
                targetType: it.targetType,
                targetCode: it.targetCode,
                targetLabel: it.targetLabel || it.targetCode,
                itemRole: it.itemRole,
                minQty: Number(it.minQty)
            })),
            draftTiers: (detail?.tiers || []).map(tr => ({
                minQty: Number(tr.minQty),
                minAmount: Number(tr.minAmount ?? 0),
                customerTier: tr.customerTier,
                discountType: tr.discountType,
                discountValue: Number(tr.discountValue)
            })),
            draftPayments: (detail?.payments || []).map(py => ({
                paymentMethodId: Number(py.paymentMethodId),
                paymentMethodLabel: `${py.paymentMethodCode} — ${py.paymentMethodName}`
            })),
            selectedChannelIds: new Set((detail?.channels || []).map(ch => Number(ch.channelId)))
        };

        const selectedDays = new Set((p?.validDays || '').split(',').map(s => s.trim()).filter(Boolean));
        const dayChecksHtml = renderList('promoitem', 'day-check', DAY_LABELS, d => ({
            val: d.val,
            label: d.label,
            checked: selectedDays.has(d.val)
        }));
        const initialUnitId = p ? (p.unitId ?? '') : '';

        body.innerHTML = renderTemplate('promoitem', 'form', {
            isEdit,
            unitOptionsHtml: buildUnitSelectOptions(initialUnitId, true, 'Semua Unit (Tanpa Batasan Unit)'),
            dayChecksHtml
        });

        const uSel = document.getElementById('crudPromoUnitSelect');
        const pSel = document.getElementById('crudPromoPartnerSelect');
        const promoTypeSel = document.getElementById('crudPromoTypeSelect');
        const discTypeSel = document.getElementById('crudPromoDiscountTypeSelect');
        const matchModeSel = document.getElementById('crudItemMatchModeSelect');
        const triggerQtyInput = document.getElementById('crudTriggerQtyInput');
        const rewardQtyInput = document.getElementById('crudRewardQtyInput');

        const isPartnerUser = state.userRoleCode === 'PARTNER' && state.userPartnerId != null;
        populatePartnerSelectEl(pSel, isPartnerUser ? String(state.userPartnerId) : p?.partnerId, 'Semua (Tanpa Batasan Partner)');
        if (isPartnerUser && pSel) {
            pSel.value = String(state.userPartnerId);
            pSel.disabled = true;
        }

        if (p) {
            fillForm(body, {
                promoId: p.promoId ?? '',
                promoCode: p.promoCode ?? '',
                promoType: p.promoType ?? 'ITEM_DISC',
                promoName: p.promoName ?? '',
                unitId: initialUnitId ?? '',
                partnerId: p.partnerId ?? '',
                itemMatchMode: p.itemMatchMode ?? 'MIX_MATCH',
                triggerQty: p.triggerQty ?? 1,
                rewardQty: p.rewardQty ?? 0,
                discountValue: p.discountValue ?? 0,
                discountValue2: p.discountValue2 ?? 0,
                bundlePrice: p.bundlePrice ?? '',
                maxDiscountAmount: p.maxDiscountAmount ?? '',
                minTxAmount: p.minTxAmount ?? 0,
                priority: p.priority ?? 100,
                validTimeFrom: p.validTimeFrom ? p.validTimeFrom.slice(0, 5) : '',
                validTimeTo: p.validTimeTo ? p.validTimeTo.slice(0, 5) : '',
                isCombinable: Boolean(p.isCombinable),
                isActive: p.isActive !== false,
                isMultiple: Boolean(p.isMultiple),
                maxMultiplePerTx: p.maxMultiplePerTx ?? '',
                rewardApplyMode: p.rewardApplyMode ?? 'CHEAPEST',
                costBearer: p.costBearer ?? 'COMPANY',
                companySharePct: p.companySharePct ?? 100,
                partnerSharePct: p.partnerSharePct ?? 0,
                bankSharePct: p.bankSharePct ?? 0,
                fundingBankNote: p.fundingBankNote ?? '',
                maxUsageTotal: p.maxUsageTotal ?? '',
                maxUsagePerSite: p.maxUsagePerSite ?? '',
                maxUsagePerMember: p.maxUsagePerMember ?? '',
                maxUsagePerTx: p.maxUsagePerTx ?? '',
                stackMode: p.stackMode ?? 'EXCLUSIVE',
                stackGroup: p.stackGroup ?? '',
                isUrgent: Boolean(p.isUrgent),
                urgentReason: p.urgentReason ?? ''
            });
        }

        // Date Range Picker (Flatpickr)
        const rangeInputEl = document.getElementById('crudPromoDateRange');
        if (typeof flatpickr === 'function' && rangeInputEl) {
            activeFormState.fpInstance = flatpickr(rangeInputEl, {
                mode: 'range',
                dateFormat: 'Y-m-d',
                allowInput: false,
                defaultDate: [activeFormState.startDateStr, activeFormState.endDateStr],
                onChange(selectedDates) {
                    if (selectedDates.length === 2) {
                        activeFormState.startDateStr = formatYmd(selectedDates[0]);
                        activeFormState.endDateStr = formatYmd(selectedDates[1]);
                    } else if (selectedDates.length === 1) {
                        activeFormState.startDateStr = formatYmd(selectedDates[0]);
                        activeFormState.endDateStr = '';
                    } else {
                        activeFormState.startDateStr = '';
                        activeFormState.endDateStr = '';
                    }
                }
            });
        } else if (rangeInputEl) {
            rangeInputEl.value = `${activeFormState.startDateStr} to ${activeFormState.endDateStr}`;
        }

        const getCurrentUnitId = () => (uSel.value ? Number(uSel.value) : null);
        const getCurrentPartnerId = () => (pSel.value ? Number(pSel.value) : null);

        const getAllowedIntersectionBrands = () => {
            const uid = getCurrentUnitId();
            const pid = getCurrentPartnerId();
            return [...state.allBrandsCache]
                .filter(b => (!uid || Number(b.unitId) === uid) && (!pid || Number(b.partnerId) === pid))
                .sort((a, b) =>
                    String(a.brandCode || '').localeCompare(String(b.brandCode || ''), 'id', { sensitivity: 'base' })
                    || (Number(a.brandId) - Number(b.brandId))
                );
        };

        const updateRoleQtyLabel = () => {
            const roleSel = document.getElementById('promoItemRole');
            const qtyLbl = document.getElementById('promoItemQtyLabel');
            if (!roleSel || !qtyLbl) return;
            const isAllReq = matchModeSel?.value === 'ALL_REQUIRED';
            if (roleSel.value === 'REWARD') {
                qtyLbl.textContent = isAllReq ? 'Qty Komponen Reward' : 'Bobot / Min Qty Reward (default 1)';
            } else {
                qtyLbl.textContent = isAllReq ? 'Qty Wajib Komponen' : 'Bobot / Min Qty Baris (default 1)';
            }
        };

        const syncMatchModeAndSummary = () => {
            const mode = matchModeSel?.value || 'MIX_MATCH';
            const triggers = activeFormState.draftItems.filter(it => it.itemRole !== 'REWARD');
            const rewards = activeFormState.draftItems.filter(it => it.itemRole === 'REWARD');
            const sumTriggerRows = triggers.reduce((acc, it) => acc + Number(it.minQty || 0), 0);

            if (triggerQtyInput) {
                if (mode === 'ALL_REQUIRED') {
                    triggerQtyInput.readOnly = true;
                    triggerQtyInput.value = String(sumTriggerRows > 0 ? sumTriggerRows : 1);
                } else {
                    triggerQtyInput.readOnly = false;
                }
            }

            const tQtyLbl = document.getElementById('crudTriggerQtyLabel');
            if (tQtyLbl) {
                tQtyLbl.textContent = mode === 'ALL_REQUIRED'
                    ? 'Total Komponen Trigger (Otomatis)'
                    : 'Total Qty Trigger (Min. Beli)';
            }

            const tQtyVal = Number(triggerQtyInput?.value || 0);
            const rQtyVal = Number(rewardQtyInput?.value || 0);

            const summaryTextEl = document.getElementById('crudTriggerRewardSummaryText');
            if (summaryTextEl) {
                const ruleText = mode === 'ALL_REQUIRED'
                    ? 'Wajib Semua Komponen'
                    : (rQtyVal > 0
                        ? `Mix & Match: Beli ${tQtyVal.toLocaleString('id-ID')} Trigger → Dapat ${rQtyVal.toLocaleString('id-ID')} Reward`
                        : `Mix & Match: Beli Min. ${tQtyVal.toLocaleString('id-ID')} dari Daftar Trigger`);
                summaryTextEl.textContent = `${ruleText} (Pool saat ini: ${triggers.length} Trigger • ${rewards.length} Reward)`;
            }

            const liveBannerEl = document.getElementById('crudItemsModeLiveBanner');
            if (liveBannerEl) {
                if (mode === 'ALL_REQUIRED') {
                    liveBannerEl.textContent = 'Aturan Aktif — WAJIB SEMUA ITEM: Pelanggan wajib membeli seluruh baris TRIGGER di bawah sesuai Qty komponen masing-masing.';
                } else if (rQtyVal > 0) {
                    liveBannerEl.textContent = `Aturan Aktif — MIX & MATCH (${tQtyVal.toLocaleString('id-ID')} Trigger → ${rQtyVal.toLocaleString('id-ID')} Reward): Pelanggan bebas memilih/campur total ${tQtyVal.toLocaleString('id-ID')} pcs dari daftar TRIGGER di bawah untuk mendapat total ${rQtyVal.toLocaleString('id-ID')} pcs dari daftar REWARD.`;
                } else {
                    liveBannerEl.textContent = `Aturan Aktif — MIX & MATCH (Min. ${tQtyVal.toLocaleString('id-ID')} Item): Pelanggan cukup membeli minimal total ${tQtyVal.toLocaleString('id-ID')} pcs gabungan (bebas campur) dari daftar item TRIGGER di bawah.`;
                }
            }

            updateRoleQtyLabel();
        };

        const syncDiscountAndBundleFields = preferredDiscType => {
            const pType = promoTypeSel.value;
            const isBundle = pType === 'BUNDLE';
            const isBxGy = pType === 'BUY_X_GET_Y';
            const prevType = preferredDiscType || discTypeSel.value;

            let opts;
            if (isBundle) {
                opts = [
                    new Option('BUNDLE_PRICE — Harga Paket Fix (Rp)', 'BUNDLE_PRICE'),
                    new Option('VALUE — Potongan Nominal Paket (Rp)', 'VALUE'),
                    new Option('RATE — Diskon Paket (%)', 'RATE')
                ];
            } else if (isBxGy) {
                opts = [
                    new Option('FREE_ITEM — Gratis Item Reward (GWP 100%)', 'FREE_ITEM'),
                    new Option('SPECIAL_PRICE — Harga Tebus Murah Reward (PWP Rp)', 'SPECIAL_PRICE'),
                    new Option('RATE — Diskon % pada Item Reward (PWP %)', 'RATE'),
                    new Option('VALUE — Potongan Rp pada Item Reward (PWP Rp)', 'VALUE')
                ];
            } else {
                opts = [
                    new Option('RATE (%)', 'RATE'),
                    new Option('VALUE (Nominal Rp)', 'VALUE'),
                    new Option('NONE', 'NONE')
                ];
            }

            discTypeSel.replaceChildren(...opts);
            if (opts.some(o => o.value === prevType)) {
                discTypeSel.value = prevType;
            } else {
                discTypeSel.value = isBundle ? 'BUNDLE_PRICE' : (isBxGy ? 'FREE_ITEM' : 'RATE');
            }

            if (!isEdit && isBxGy && rewardQtyInput && Number(rewardQtyInput.value || 0) === 0) {
                rewardQtyInput.value = '1';
            }

            const dType = discTypeSel.value;
            const isBundlePrice = isBundle && dType === 'BUNDLE_PRICE';
            const showTopHint = isBundle || isBxGy;
            const hintBoxEl = document.getElementById('crudBundlePriceHint');
            const hintTextEl = document.getElementById('crudBundlePriceHintText');
            if (hintBoxEl && hintTextEl) {
                hintBoxEl.classList.toggle('d-none', !showTopHint);
                if (isBundle) {
                    hintTextEl.textContent = 'Bundling (Fix Value / Diskon): pilih MIX_MATCH jika pelanggan bebas memilih minimal N item dari daftar SKU (mis. SKU A..G beli min. 3), atau pilih ALL_REQUIRED untuk paket set wajib.';
                } else if (isBxGy) {
                    hintTextEl.textContent = 'Beli X Dapat Y / GWP / PWP: isi Total Qty Trigger (mis. 3) dan Total Qty Reward (mis. 2), lalu centang daftar SKU Trigger & SKU Reward di tab Item Promo.';
                }
            }

            document.getElementById('crudBundlePriceCol')?.classList.toggle('d-none', !isBundlePrice);
            document.getElementById('crudDiscountValueCol')?.classList.toggle('d-none', isBundlePrice || dType === 'NONE');
            document.getElementById('crudDiscountValue2Col')?.classList.toggle('d-none', dType !== 'RATE');
            document.getElementById('crudMaxDiscountCol')?.classList.toggle('d-none', dType !== 'RATE');

            const valLabelEl = document.getElementById('crudDiscountValueLabel');
            if (valLabelEl) {
                if (dType === 'SPECIAL_PRICE') valLabelEl.textContent = 'Harga Tebus Reward / PWP (Rp)';
                else if (dType === 'FREE_ITEM') valLabelEl.textContent = 'Maks. Kelipatan Gratis per Struk';
                else if (dType === 'RATE') valLabelEl.textContent = 'Nilai Diskon (%)';
                else valLabelEl.textContent = 'Nilai Potongan (Rp)';
            }
            const valInputEl = document.getElementById('crudDiscountValueInput');
            if (valInputEl && dType === 'FREE_ITEM' && (!valInputEl.value || Number(valInputEl.value) <= 0)) {
                valInputEl.value = '1';
            }

            const sectionTitleEl = document.getElementById('crudBenefitSectionTitle');
            if (sectionTitleEl) {
                sectionTitleEl.textContent = isBundle
                    ? 'Skema, Harga Paket & Kuota Bundling'
                    : (isBxGy ? 'Skema Benefit Reward (GWP / PWP) & Kuota Qty' : 'Skema Diskon & Kuota Item');
            }
            const discTypeLabelEl = document.getElementById('crudDiscountTypeLabel');
            if (discTypeLabelEl) {
                discTypeLabelEl.textContent = isBundle
                    ? 'Skema Paket Bundling'
                    : (isBxGy ? 'Skema Reward (GWP / PWP)' : 'Tipe Diskon');
            }

            const hintEl = document.getElementById('crudPromoTypeHintText');
            if (hintEl) {
                hintEl.textContent = TYPE_HINTS[pType] || '';
            }
            syncMatchModeAndSummary();
        };

        // Tab 2: Multi-SKU Checklist & Non-SKU Target Controls
        const targetTypeSel = document.getElementById('promoTargetType');
        const targetCodeSel = document.getElementById('promoTargetCodeSelect');
        const skuQuickSearchEl = document.getElementById('promoSkuQuickSearch');
        const multiSkuListEl = document.getElementById('promoMultiSkuList');

        const resolveTargetLabel = (targetType, targetCode) => {
            if (targetType === 'SKU') {
                const sk = (options.skus || []).find(s => s.skuCode === targetCode);
                return sk ? sk.skuName : targetCode;
            }
            if (targetType === 'BRAND') {
                const br = (options.brands || []).find(b => b.brandCode === targetCode || String(b.brandId) === targetCode);
                return br ? br.brandName : targetCode;
            }
            return `Kategori ${targetCode}`;
        };

        const getTriggerBrandIds = () => {
            const ids = new Set();
            (activeFormState?.draftItems || []).forEach(it => {
                if (it.targetType === 'BRAND' && it.itemRole === 'TRIGGER') {
                    const br = (options.brands || []).find(b => b.brandCode === it.targetCode || String(b.brandId) === it.targetCode);
                    if (br) ids.add(Number(br.brandId));
                }
            });
            return ids;
        };

        const getScopedSkus = () => {
            const currentRole = document.getElementById('promoItemRole')?.value || 'TRIGGER';
            if (currentRole === 'REWARD') {
                return options.skus || [];
            }
            const uid = getCurrentUnitId();
            const pid = getCurrentPartnerId();
            const brandSet = getTriggerBrandIds();
            return (options.skus || []).filter(s =>
                (!uid || Number(s.unitId) === uid)
                && (brandSet.size === 0 || brandSet.has(Number(s.brandId)))
                && (!pid || Number(s.partnerId) === pid)
            );
        };

        const SEARCHABLE_MULTI_TYPES = new Set(['SKU', 'PRODUCT', 'BRAND']);

        const getMultiPickerItems = () => {
            const t = targetTypeSel.value || 'SKU';
            const currentRole = document.getElementById('promoItemRole')?.value || 'TRIGGER';
            if (t === 'BRAND') {
                const list = currentRole === 'REWARD'
                    ? (options.brands || [])
                    : getAllowedIntersectionBrands();
                return list.map(b => ({
                    code: b.brandCode,
                    name: b.brandName || b.brandCode,
                    meta: `#${b.brandId}`,
                    tooltip: `${b.brandCode} — ${b.brandName} (#${b.brandId})`,
                    searchText: `${b.brandCode} ${b.brandName || ''} ${b.brandId}`.toLowerCase()
                }));
            }
            if (t === 'PRODUCT') {
                const productMetaMap = new Map();
                getScopedSkus().forEach(s => {
                    if (s.productCode && !productMetaMap.has(s.productCode)) {
                        productMetaMap.set(s.productCode, `${s.brandCode || '-'} • ${s.category || '-'}`);
                    }
                });
                const codes = currentRole === 'REWARD' || (!getCurrentUnitId() && !getCurrentPartnerId() && getTriggerBrandIds().size === 0)
                    ? (options.products || [])
                    : Array.from(productMetaMap.keys()).sort();
                return codes.map(pCode => ({
                    code: pCode,
                    name: '',
                    meta: productMetaMap.get(pCode) || 'PRODUCT',
                    tooltip: pCode,
                    searchText: `${pCode} ${productMetaMap.get(pCode) || ''}`.toLowerCase()
                }));
            }
            return getScopedSkus().map(s => ({
                code: s.skuCode,
                name: s.skuName || s.skuCode,
                meta: `${s.brandCode || '-'} • Rp ${formatNumberComma(s.sellprice)}`,
                tooltip: `${s.skuCode} — ${s.skuName} (${s.brandCode} • ${s.category} • Rp ${formatNumberComma(s.sellprice)})`,
                searchText: `${s.skuCode} ${s.skuName || ''} ${s.brandCode || ''} ${s.category || ''} ${s.productCode || ''}`.toLowerCase()
            }));
        };

        const getFilteredMultiItems = () => {
            const items = getMultiPickerItems();
            const kw = (skuQuickSearchEl?.value || '').trim().toLowerCase();
            if (!kw) return items;
            return items.filter(it => it.searchText.includes(kw));
        };

        const updateCheckedSkuBadge = () => {
            const badgeEl = document.getElementById('promoSkuCheckedCountBadge');
            if (badgeEl) {
                badgeEl.textContent = String(activeFormState.checkedSkuCodes.size);
            }
        };

        const renderMultiSkuChecklist = () => {
            if (!multiSkuListEl) return;
            const t = targetTypeSel.value || 'SKU';
            if (!SEARCHABLE_MULTI_TYPES.has(t)) return;

            const allItems = getMultiPickerItems();
            const scopedSet = new Set(allItems.map(it => it.code));
            Array.from(activeFormState.checkedSkuCodes).forEach(code => {
                if (!scopedSet.has(code)) activeFormState.checkedSkuCodes.delete(code);
            });
            updateCheckedSkuBadge();

            const filtered = getFilteredMultiItems();
            if (!filtered.length) {
                const emptyMessages = {
                    SKU: 'Tidak ada SKU yang cocok pada cakupan Unit / Partner / Brand saat ini.',
                    PRODUCT: 'Tidak ada Kode Produk (PRODUCT) yang cocok dengan pencarian/cakupan saat ini.',
                    BRAND: 'Tidak ada Brand yang cocok dengan pencarian/cakupan saat ini.'
                };
                multiSkuListEl.innerHTML = renderTemplate('promoitem', 'sku-picker-empty', {
                    emptyMessage: emptyMessages[t] || 'Data tidak ditemukan.'
                });
                return;
            }
            const currentRole = document.getElementById('promoItemRole')?.value || 'TRIGGER';
            const existingInRole = new Set(
                activeFormState.draftItems
                    .filter(it => it.targetType === t && it.itemRole === currentRole)
                    .map(it => it.targetCode)
            );

            const maxRender = 200;
            const slice = filtered.slice(0, maxRender);
            const itemsHtml = renderList('promoitem', 'sku-picker-item', slice, it => ({
                code: it.code,
                name: it.name,
                meta: it.meta,
                tooltip: it.tooltip,
                checked: activeFormState.checkedSkuCodes.has(it.code),
                alreadyInRole: existingInRole.has(it.code)
            }));

            multiSkuListEl.innerHTML = renderTemplate('promoitem', 'sku-picker-list', {
                itemsHtml,
                hasMoreNote: filtered.length > maxRender,
                moreNoteText: `Menampilkan ${maxRender} dari ${filtered.length.toLocaleString('id-ID')} ${t}. Gunakan kotak pencarian di atas untuk mempersempit daftar.`
            });

            multiSkuListEl.querySelectorAll('.promo-sku-chk').forEach(chk => {
                chk.addEventListener('change', () => {
                    if (chk.checked) activeFormState.checkedSkuCodes.add(chk.value);
                    else activeFormState.checkedSkuCodes.delete(chk.value);
                    updateCheckedSkuBadge();
                });
            });
        };

        const catGroupWrap = document.getElementById('promoCategoryGroupFilterWrap');
        const catGroupSel = document.getElementById('promoCategoryGroupFilter');

        const populateCategorySelectByGroup = () => {
            const selectedGroId = catGroupSel?.value ? Number(catGroupSel.value) : null;
            const catOpts = (options.categoryOptions || []).filter(c => !selectedGroId || Number(c.groId) === selectedGroId);
            if (catOpts.length) {
                targetCodeSel.replaceChildren(
                    ...catOpts.map(c => new Option(`${c.ctgCode} — ${c.ctgName} (${c.groName})`, String(c.ctgId)))
                );
            } else {
                const scopedSkus = getScopedSkus();
                const scopedCats = Array.from(new Set(scopedSkus.map(s => s.category).filter(Boolean))).sort();
                const cats = scopedCats.length ? scopedCats : (options.categories || []);
                targetCodeSel.replaceChildren(...cats.map(c => new Option(c, c)));
            }
        };

        catGroupSel?.addEventListener('change', populateCategorySelectByGroup);

        const refreshItemTargetControls = () => {
            const prevType = targetTypeSel.value || 'SKU';

            const typeOptions = [
                new Option('SKU (Produk — Bisa Pilih Banyak)', 'SKU'),
                new Option('PRODUCT (Kode Produk — Bisa Pilih Banyak)', 'PRODUCT'),
                new Option('BRAND (Merek — Bisa Pilih Banyak)', 'BRAND'),
                new Option('SEASON (Season Fashion)', 'SEASON'),
                new Option('CATEGORY (Kategori)', 'CATEGORY'),
                new Option('GROUP (Grup SKU)', 'GROUP')
            ];
            targetTypeSel.replaceChildren(...typeOptions);
            targetTypeSel.value = typeOptions.some(o => o.value === prevType) ? prevType : 'SKU';

            const t = targetTypeSel.value;
            const isMultiSearchMode = SEARCHABLE_MULTI_TYPES.has(t);
            document.getElementById('promoMultiSkuPickerWrap')?.classList.toggle('d-none', !isMultiSearchMode);
            document.getElementById('promoSingleTargetSelectWrap')?.classList.toggle('d-none', isMultiSearchMode);
            document.getElementById('promoSingleTargetActionCol')?.classList.toggle('d-none', isMultiSearchMode);
            catGroupWrap?.classList.toggle('d-none', t !== 'CATEGORY');

            if (isMultiSearchMode) {
                const labelEl = document.getElementById('promoMultiPickerLabel');
                if (labelEl) {
                    if (t === 'PRODUCT') labelEl.textContent = 'Pilih Kode Produk / PRODUCT (Bisa Centang Banyak Sekaligus)';
                    else if (t === 'BRAND') labelEl.textContent = 'Pilih Brand / Merek (Bisa Centang Banyak Sekaligus)';
                    else labelEl.textContent = 'Pilih Produk / SKU (Bisa Centang Banyak Sekaligus)';
                }
                if (skuQuickSearchEl) {
                    if (t === 'PRODUCT') skuQuickSearchEl.placeholder = 'Ketik kode produk (PRODUCT) untuk memfilter...';
                    else if (t === 'BRAND') skuQuickSearchEl.placeholder = 'Ketik kode atau nama brand untuk memfilter...';
                    else skuQuickSearchEl.placeholder = 'Ketik kode SKU, nama produk, brand, atau kategori untuk memfilter...';
                }
                renderMultiSkuChecklist();
                return;
            }

            if (t === 'GROUP') {
                const groupOpts = options.groupOptions || [];
                if (groupOpts.length) {
                    targetCodeSel.replaceChildren(
                        ...groupOpts.map(g => new Option(g.groDescr ? `${g.groName} — ${g.groDescr}` : g.groName, String(g.groId)))
                    );
                } else {
                    const groups = options.groups || [];
                    targetCodeSel.replaceChildren(...groups.map(g => new Option(g, g)));
                }
            } else if (t === 'SEASON') {
                const seasonOpts = options.seasonOptions || [];
                if (seasonOpts.length) {
                    targetCodeSel.replaceChildren(
                        ...seasonOpts.map(s => new Option(`${s.seaCode} — ${s.seaName} (#${s.seaId})`, String(s.seaId)))
                    );
                } else {
                    const seasons = options.seasons || [];
                    targetCodeSel.replaceChildren(...seasons.map(s => new Option(`Season ${s}`, s)));
                }
            } else if (t === 'PRODUCT') {
                const products = options.products || [];
                targetCodeSel.replaceChildren(...products.map(pr => new Option(pr, pr)));
            } else {
                if (catGroupSel) {
                    const prevGro = catGroupSel.value;
                    const groupOpts = options.groupOptions || [];
                    catGroupSel.replaceChildren(
                        new Option('Semua Group', ''),
                        ...groupOpts.map(g => new Option(g.groName, String(g.groId)))
                    );
                    if (prevGro && groupOpts.some(g => String(g.groId) === prevGro)) catGroupSel.value = prevGro;
                }
                populateCategorySelectByGroup();
            }
        };

        const renderDraftItemsTable = () => {
            const tbody = document.getElementById('crudPromoItemsTbody');
            const badge = document.getElementById('crudPromoItemCountBadge');
            if (badge) badge.textContent = String(activeFormState.draftItems.length);
            syncMatchModeAndSummary();
            if (!tbody) return;
            tbody.innerHTML = renderList(
                'promoitem',
                'item-row',
                activeFormState.draftItems,
                (it, idx) => ({
                    idx,
                    targetType: it.targetType,
                    targetCode: it.targetCode,
                    targetLabel: it.targetLabel || resolveTargetLabel(it.targetType, it.targetCode),
                    itemRole: it.itemRole,
                    isReward: it.itemRole === 'REWARD',
                    minQtyText: Number(it.minQty).toLocaleString('id-ID'),
                    showAction: true
                }),
                'item-empty',
                { colSpan: 6 }
            );
            tbody.querySelectorAll('.del-draft-item-btn').forEach(btn => {
                btn.addEventListener('click', () => {
                    activeFormState.draftItems.splice(Number(btn.dataset.idx), 1);
                    renderDraftItemsTable();
                    renderSitesPicker();
                    if (targetTypeSel.value === 'SKU') renderMultiSkuChecklist();
                });
            });
        };

        // Tab 3: Scope Site Checkboxes
        const getEligibleSites = () => {
            const uid = getCurrentUnitId();
            const brandSet = getTriggerBrandIds();
            return (options.sites || []).filter(s => {
                const unitMatch = !uid || !(s.unitIds || []).length || s.unitIds.includes(uid);
                const brandMatch = brandSet.size === 0
                    || !(s.explicitBrandIds || []).length
                    || s.explicitBrandIds.some(bid => brandSet.has(Number(bid)));
                return unitMatch && brandMatch;
            });
        };

        const updateSiteBadge = () => {
            const badge = document.getElementById('crudPromoSiteCountBadge');
            if (badge) {
                badge.textContent = activeFormState.selectedSiteIds.size > 0
                    ? `${activeFormState.selectedSiteIds.size} Site`
                    : 'Semua';
            }
        };

        const renderSitesPicker = () => {
            const eligibleSites = getEligibleSites();
            const eligibleIds = new Set(eligibleSites.map(s => Number(s.siteId)));
            Array.from(activeFormState.selectedSiteIds).forEach(sid => {
                if (!eligibleIds.has(sid)) activeFormState.selectedSiteIds.delete(sid);
            });
            updateSiteBadge();

            const container = document.getElementById('crudPromoSitesContainer');
            if (!container) return;
            container.innerHTML = renderList(
                'promoitem',
                'site-check',
                eligibleSites,
                s => ({
                    siteId: s.siteId,
                    siteCode: s.siteCode,
                    siteName: s.siteName,
                    checked: activeFormState.selectedSiteIds.has(Number(s.siteId))
                }),
                'site-empty'
            );
            container.querySelectorAll('.promo-site-chk').forEach(chk => {
                chk.addEventListener('change', () => {
                    const sid = Number(chk.value);
                    if (chk.checked) activeFormState.selectedSiteIds.add(sid);
                    else activeFormState.selectedSiteIds.delete(sid);
                    updateSiteBadge();
                });
            });
        };

        // Tab 4: Draft Tiers Table
        const renderDraftTiersTable = () => {
            const tbody = document.getElementById('crudPromoTiersTbody');
            const badge = document.getElementById('crudPromoTierCountBadge');
            if (badge) badge.textContent = String(activeFormState.draftTiers.length);
            if (!tbody) return;
            tbody.innerHTML = renderList(
                'promoitem',
                'tier-row',
                activeFormState.draftTiers,
                (tr, idx) => ({
                    idx,
                    minQtyText: Number(tr.minQty).toLocaleString('id-ID'),
                    minAmountText: formatNumberComma(tr.minAmount ?? 0),
                    customerTier: tr.customerTier,
                    discountType: tr.discountType,
                    discountValueText: tr.discountType === 'RATE'
                        ? `${Number(tr.discountValue)}%`
                        : `Rp ${formatNumberComma(tr.discountValue)}`,
                    showAction: true
                }),
                'tier-empty',
                { colSpan: 6 }
            );
            tbody.querySelectorAll('.del-draft-tier-btn').forEach(btn => {
                btn.addEventListener('click', () => {
                    activeFormState.draftTiers.splice(Number(btn.dataset.idx), 1);
                    renderDraftTiersTable();
                });
            });
        };

        // Event Listeners inside Form
        uSel.addEventListener('change', () => {
            refreshItemTargetControls();
            renderSitesPicker();
        });
        pSel.addEventListener('change', () => {
            refreshItemTargetControls();
        });

        promoTypeSel.addEventListener('change', () => syncDiscountAndBundleFields(null));
        discTypeSel.addEventListener('change', () => syncDiscountAndBundleFields(discTypeSel.value));
        matchModeSel?.addEventListener('change', syncMatchModeAndSummary);
        triggerQtyInput?.addEventListener('input', syncMatchModeAndSummary);
        rewardQtyInput?.addEventListener('input', syncMatchModeAndSummary);

        document.getElementById('promoItemRole')?.addEventListener('change', () => {
            updateRoleQtyLabel();
            refreshItemTargetControls();
        });
        document.getElementById('gotoPromoItemsTabBtn')?.addEventListener('click', () => {
            const tabBtn = body.querySelector('[data-bs-target="#crudPromoItemsPane"]');
            if (tabBtn) bootstrap.Tab.getOrCreateInstance(tabBtn).show();
        });

        targetTypeSel.addEventListener('change', () => {
            activeFormState.checkedSkuCodes.clear();
            if (skuQuickSearchEl) skuQuickSearchEl.value = '';
            refreshItemTargetControls();
        });
        skuQuickSearchEl?.addEventListener('input', renderMultiSkuChecklist);

        document.getElementById('promoSkuSelectVisibleBtn')?.addEventListener('click', () => {
            getFilteredMultiItems().slice(0, 200).forEach(it => activeFormState.checkedSkuCodes.add(it.code));
            renderMultiSkuChecklist();
        });
        document.getElementById('promoSkuClearSelectionBtn')?.addEventListener('click', () => {
            activeFormState.checkedSkuCodes.clear();
            renderMultiSkuChecklist();
        });

        document.getElementById('addCheckedPromoSkusBtn')?.addEventListener('click', () => {
            const tType = targetTypeSel.value || 'SKU';
            if (activeFormState.checkedSkuCodes.size === 0) {
                showNotice(`Centang minimal 1 ${tType} terlebih dahulu.`, 'warning');
                return;
            }
            const roleSel = document.getElementById('promoItemRole');
            const role = roleSel?.value || 'TRIGGER';
            const minQty = Number(document.getElementById('promoItemMinQty').value || 1);
            if (!(minQty > 0)) {
                showNotice('Qty baris item harus lebih dari 0.', 'warning');
                return;
            }
            let addedCount = 0;
            activeFormState.checkedSkuCodes.forEach(code => {
                const duplicate = activeFormState.draftItems.find(
                    it => it.targetType === tType && it.targetCode === code && it.itemRole === role
                );
                if (duplicate) {
                    duplicate.minQty = minQty;
                } else {
                    activeFormState.draftItems.push({
                        targetType: tType,
                        targetCode: code,
                        targetLabel: resolveTargetLabel(tType, code),
                        itemRole: role,
                        minQty
                    });
                    addedCount += 1;
                }
            });
            activeFormState.checkedSkuCodes.clear();
            if (role === 'TRIGGER' && Number(rewardQtyInput?.value || 0) > 0 && roleSel) {
                const hasReward = activeFormState.draftItems.some(it => it.itemRole === 'REWARD');
                if (!hasReward) {
                    roleSel.value = 'REWARD';
                    updateRoleQtyLabel();
                }
            }
            renderDraftItemsTable();
            renderSitesPicker();
            renderMultiSkuChecklist();
            if (addedCount > 0) {
                showNotice(`${addedCount} ${tType} berhasil ditambahkan ke daftar item promo.`, 'success');
            }
        });

        document.getElementById('addDraftPromoItemBtn')?.addEventListener('click', () => {
            const tType = targetTypeSel.value;
            const tCode = targetCodeSel.value;
            if (!tCode) {
                showNotice('Pilih target item promo terlebih dahulu.', 'warning');
                return;
            }
            const roleSel = document.getElementById('promoItemRole');
            const role = roleSel?.value || 'TRIGGER';
            const minQty = Number(document.getElementById('promoItemMinQty').value || 1);
            if (!(minQty > 0)) {
                showNotice('Qty item harus lebih dari 0.', 'warning');
                return;
            }
            const duplicate = activeFormState.draftItems.find(
                it => it.targetType === tType && it.targetCode === tCode && it.itemRole === role
            );
            if (duplicate) {
                duplicate.minQty = minQty;
            } else {
                activeFormState.draftItems.push({
                    targetType: tType,
                    targetCode: tCode,
                    targetLabel: resolveTargetLabel(tType, tCode),
                    itemRole: role,
                    minQty
                });
            }
            if (role === 'TRIGGER' && Number(rewardQtyInput?.value || 0) > 0 && roleSel) {
                const hasReward = activeFormState.draftItems.some(it => it.itemRole === 'REWARD');
                if (!hasReward) {
                    roleSel.value = 'REWARD';
                    updateRoleQtyLabel();
                }
            }
            renderDraftItemsTable();
        });

        document.getElementById('clearAllDraftPromoItemsBtn')?.addEventListener('click', () => {
            activeFormState.draftItems = [];
            renderDraftItemsTable();
            if (targetTypeSel.value === 'SKU') renderMultiSkuChecklist();
        });

        document.getElementById('selectAllPromoSitesBtn')?.addEventListener('click', () => {
            getEligibleSites().forEach(s => activeFormState.selectedSiteIds.add(Number(s.siteId)));
            renderSitesPicker();
        });
        document.getElementById('clearPromoSitesBtn')?.addEventListener('click', () => {
            activeFormState.selectedSiteIds.clear();
            renderSitesPicker();
        });

        document.getElementById('addDraftPromoTierBtn')?.addEventListener('click', () => {
            const minQty = Number(document.getElementById('tierMinQty').value || 1);
            const minAmount = Number(document.getElementById('tierMinAmount')?.value || 0);
            const customerTier = document.getElementById('tierCustomer').value || 'ALL';
            const discountType = document.getElementById('tierDiscType').value || 'RATE';
            const discountValue = Number(document.getElementById('tierDiscValue').value || 0);
            if (!(minQty > 0)) {
                showNotice('Min Qty tier harus lebih dari 0.', 'warning');
                return;
            }
            activeFormState.draftTiers.push({
                minQty,
                minAmount,
                customerTier,
                discountType,
                discountValue
            });
            renderDraftTiersTable();
        });

        // Cost Sharing Bearer Auto-Sync
        const costBearerSel = document.getElementById('crudCostBearerSelect');
        const companyShareEl = document.getElementById('crudCompanySharePct');
        const partnerShareEl = document.getElementById('crudPartnerSharePct');
        const bankShareEl = document.getElementById('crudBankSharePct');
        const syncCostBearerUi = (applyDefaults = false) => {
            const bearer = costBearerSel?.value || 'COMPANY';
            const isShared = bearer === 'SHARED';
            if (applyDefaults && !isShared) {
                if (companyShareEl) companyShareEl.value = bearer === 'COMPANY' ? '100' : '0';
                if (partnerShareEl) partnerShareEl.value = bearer === 'PARTNER' ? '100' : '0';
                if (bankShareEl) bankShareEl.value = bearer === 'BANK' ? '100' : '0';
            }
            if (companyShareEl) companyShareEl.readOnly = !isShared;
            if (partnerShareEl) partnerShareEl.readOnly = !isShared;
            if (bankShareEl) bankShareEl.readOnly = !isShared;
        };
        costBearerSel?.addEventListener('change', () => syncCostBearerUi(true));
        syncCostBearerUi(false);

        // Tab 5: Payment Methods & Channels
        const pmSel = document.getElementById('promoPaymentMethodSelect');
        if (pmSel) {
            pmSel.replaceChildren(
                new Option('-- Pilih Metode Pembayaran --', ''),
                ...(options.paymentMethods || []).map(pm => new Option(`${pm.paymentMethodCode} — ${pm.paymentMethodName}`, String(pm.paymentMethodId)))
            );
        }
        const updatePayChBadge = () => {
            const b = document.getElementById('crudPromoPayChBadge');
            if (!b) return;
            const total = activeFormState.draftPayments.length + activeFormState.selectedChannelIds.size;
            b.textContent = total > 0 ? String(total) : 'Semua';
        };
        const renderDraftPaymentsTable = () => {
            const tbody = document.getElementById('crudPromoPaymentsTbody');
            updatePayChBadge();
            if (!tbody) return;
            tbody.innerHTML = renderList(
                'promoitem',
                'payment-row',
                activeFormState.draftPayments,
                (py, idx) => ({
                    idx,
                    paymentMethodLabel: py.paymentMethodLabel
                }),
                'payment-empty'
            );
            tbody.querySelectorAll('.del-draft-payment-btn').forEach(btn => {
                btn.addEventListener('click', () => {
                    activeFormState.draftPayments.splice(Number(btn.dataset.idx), 1);
                    renderDraftPaymentsTable();
                });
            });
        };
        document.getElementById('addDraftPromoPaymentBtn')?.addEventListener('click', () => {
            const pmId = pmSel?.value ? Number(pmSel.value) : null;
            if (!pmId) {
                showNotice('Pilih metode pembayaran terlebih dahulu.', 'warning');
                pmSel?.focus();
                return;
            }
            const pmLabel = pmSel.options[pmSel.selectedIndex]?.text || `#${pmId}`;
            if (activeFormState.draftPayments.some(py => Number(py.paymentMethodId) === pmId)) {
                showNotice('Metode pembayaran tersebut sudah ada di daftar.', 'warning');
                return;
            }
            activeFormState.draftPayments.push({
                paymentMethodId: pmId,
                paymentMethodLabel: pmLabel
            });
            renderDraftPaymentsTable();
        });
        const renderChannelsPicker = () => {
            const container = document.getElementById('crudPromoChannelsContainer');
            updatePayChBadge();
            if (!container) return;
            container.innerHTML = renderList(
                'promoitem',
                'channel-check',
                options.channels || [],
                ch => ({
                    channelId: ch.channelId,
                    channelCode: ch.channelCode,
                    channelName: ch.channelName,
                    checked: activeFormState.selectedChannelIds.has(Number(ch.channelId))
                })
            );
            container.querySelectorAll('.promo-channel-chk').forEach(chk => {
                chk.addEventListener('change', () => {
                    const cid = Number(chk.value);
                    if (chk.checked) activeFormState.selectedChannelIds.add(cid);
                    else activeFormState.selectedChannelIds.delete(cid);
                    updatePayChBadge();
                });
            });
        };

        // Initial Renders
        syncDiscountAndBundleFields(p?.discountType || (p?.promoType === 'BUNDLE' ? 'BUNDLE_PRICE' : 'RATE'));
        refreshItemTargetControls();
        renderDraftItemsTable();
        renderSitesPicker();
        renderDraftTiersTable();
        renderDraftPaymentsTable();
        renderChannelsPicker();
    },
    buildPayload(payload, formEl) {
        if (!activeFormState?.startDateStr) {
            showNotice('Silakan pilih rentang tanggal periode berlaku promo.', 'warning');
            return false;
        }
        const startDate = activeFormState.startDateStr;
        const endDate = activeFormState.endDateStr || activeFormState.startDateStr;

        payload.promoId = payload.promoId ? Number(payload.promoId) : null;
        payload.unitId = payload.unitId ? Number(payload.unitId) : null;
        payload.partnerId = (state.userRoleCode === 'PARTNER' && state.userPartnerId != null)
            ? Number(state.userPartnerId)
            : (payload.partnerId ? Number(payload.partnerId) : null);
        payload.brandIds = [];

        payload.startAt = `${startDate}T00:00:00`;
        payload.endAt = `${endDate}T23:59:59`;

        const isBundle = payload.promoType === 'BUNDLE';
        const isBundlePrice = isBundle && payload.discountType === 'BUNDLE_PRICE';
        if (isBundlePrice) {
            const bp = payload.bundlePrice !== '' && payload.bundlePrice != null ? Number(payload.bundlePrice) : 0;
            if (!(bp > 0)) {
                showNotice('Masukkan Harga Paket Bundling (Rp) lebih dari 0 pada bagian Skema & Harga Paket.', 'warning');
                return false;
            }
            payload.bundlePrice = bp;
            payload.discountValue = 0;
        } else {
            payload.bundlePrice = null;
            payload.discountValue = Number(payload.discountValue || 0);
            if (payload.discountType === 'SPECIAL_PRICE' && !(payload.discountValue > 0)) {
                showNotice('Masukkan Harga Tebus Reward / PWP (Rp) lebih dari 0 (gunakan skema FREE_ITEM jika hadiah gratis 100%).', 'warning');
                return false;
            }
        }

        payload.minTxAmount = Number(payload.minTxAmount || 0);
        payload.itemMatchMode = payload.itemMatchMode || 'MIX_MATCH';
        payload.triggerQty = payload.triggerQty !== '' && payload.triggerQty != null ? Number(payload.triggerQty) : 1;
        payload.rewardQty = payload.rewardQty !== '' && payload.rewardQty != null ? Number(payload.rewardQty) : 0;

        if (payload.triggerQty < 0 || payload.rewardQty < 0) {
            showNotice('Total Qty Trigger dan Total Qty Reward tidak boleh bernilai negatif.', 'warning');
            return false;
        }
        if (payload.itemMatchMode === 'MIX_MATCH'
            && payload.promoType !== 'TX_DISC'
            && payload.triggerQty === 0
            && payload.minTxAmount <= 0) {
            showNotice('Pada mode Mix & Match, isi Total Qty Trigger lebih dari 0 (atau isi Min. Belanja Transaksi).', 'warning');
            return false;
        }
        if (payload.rewardQty > 0 && !activeFormState.draftItems.some(it => it.itemRole === 'REWARD')) {
            showNotice('Total Qty Reward diisi lebih dari 0, silakan tambahkan minimal 1 item dengan peran REWARD pada tab Item Promo.', 'warning');
            return false;
        }

        payload.priority = Number(payload.priority || 100);
        payload.maxDiscountAmount = (!isBundlePrice && payload.discountType === 'RATE' && payload.maxDiscountAmount !== '')
            ? Number(payload.maxDiscountAmount)
            : null;
        payload.isCombinable = Boolean(formEl.querySelector('[name="isCombinable"]')?.checked);

        payload.validTimeFrom = payload.validTimeFrom
            ? (payload.validTimeFrom.length === 5 ? `${payload.validTimeFrom}:00` : payload.validTimeFrom)
            : null;
        payload.validTimeTo = payload.validTimeTo
            ? (payload.validTimeTo.length === 5 ? `${payload.validTimeTo}:00` : payload.validTimeTo)
            : null;
        const days = Array.from(formEl.querySelectorAll('.promo-day-chk:checked')).map(c => c.value);
        payload.validDays = days.length > 0 && days.length < 7 ? days.join(',') : null;

        payload.discountValue2 = payload.discountType === 'RATE' ? Number(payload.discountValue2 || 0) : 0;
        payload.isMultiple = Boolean(formEl.querySelector('[name="isMultiple"]')?.checked);
        payload.maxMultiplePerTx = payload.maxMultiplePerTx !== '' && payload.maxMultiplePerTx != null ? Number(payload.maxMultiplePerTx) : null;
        payload.rewardApplyMode = payload.rewardApplyMode || 'CHEAPEST';

        payload.costBearer = payload.costBearer || 'COMPANY';
        payload.companySharePct = Number(payload.companySharePct ?? 100);
        payload.partnerSharePct = Number(payload.partnerSharePct ?? 0);
        payload.bankSharePct = Number(payload.bankSharePct ?? 0);
        payload.fundingBankNote = payload.fundingBankNote && payload.fundingBankNote.trim() ? payload.fundingBankNote.trim() : null;

        payload.maxUsageTotal = payload.maxUsageTotal !== '' && payload.maxUsageTotal != null ? Number(payload.maxUsageTotal) : null;
        payload.maxUsagePerSite = payload.maxUsagePerSite !== '' && payload.maxUsagePerSite != null ? Number(payload.maxUsagePerSite) : null;
        payload.maxUsagePerMember = payload.maxUsagePerMember !== '' && payload.maxUsagePerMember != null ? Number(payload.maxUsagePerMember) : null;
        payload.maxUsagePerTx = payload.maxUsagePerTx !== '' && payload.maxUsagePerTx != null ? Number(payload.maxUsagePerTx) : null;

        payload.stackMode = payload.stackMode || 'EXCLUSIVE';
        payload.stackGroup = payload.stackGroup && payload.stackGroup.trim() ? payload.stackGroup.trim() : null;
        payload.isUrgent = Boolean(formEl.querySelector('[name="isUrgent"]')?.checked);
        payload.urgentReason = payload.urgentReason && payload.urgentReason.trim() ? payload.urgentReason.trim() : null;
        if (payload.isUrgent && !payload.urgentReason) {
            showNotice('Alasan Urgent wajib diisi apabila centang Urgent (H-n) aktif.', 'warning');
            return false;
        }

        payload.siteIds = Array.from(activeFormState.selectedSiteIds);
        payload.items = activeFormState.draftItems.map(it => ({
            targetType: it.targetType,
            targetCode: it.targetCode,
            itemRole: it.itemRole,
            minQty: Number(it.minQty)
        }));
        payload.tiers = activeFormState.draftTiers.map(tr => ({
            minQty: Number(tr.minQty),
            minAmount: Number(tr.minAmount ?? 0),
            customerTier: tr.customerTier,
            discountType: tr.discountType,
            discountValue: Number(tr.discountValue)
        }));
        payload.payments = activeFormState.draftPayments.map(py => ({
            paymentMethodId: Number(py.paymentMethodId)
        }));
        payload.channelIds = Array.from(activeFormState.selectedChannelIds);
        return true;
    },
    describeForDelete(row) {
        return `Promo Item: ${row.promoCode} — ${row.promoName} (#${row.promoId})`;
    },
    initEvents() {
        const crudModalEl = document.getElementById('crudModal');
        if (crudModalEl) {
            crudModalEl.addEventListener('hidden.bs.modal', destroyPromoRangePicker);
        }

        const promoSearchBtnEl = document.getElementById('promoSearchBtn');
        if (!promoSearchBtnEl) return;
        promoSearchBtnEl.addEventListener('click', () => {
            resetTabPage('promoitem');
            loadTab('promoitem');
        });
        const promoUnitFilterEl = document.getElementById('promoUnitFilter');
        if (promoUnitFilterEl) {
            promoUnitFilterEl.addEventListener('change', () => {
                refreshPromoBrandFilterDropdown();
                resetTabPage('promoitem');
                loadTab('promoitem');
            });
        }
        const promoPartnerFilterEl = document.getElementById('promoPartnerFilter');
        if (promoPartnerFilterEl) {
            promoPartnerFilterEl.addEventListener('change', () => {
                refreshPromoBrandFilterDropdown();
                resetTabPage('promoitem');
                loadTab('promoitem');
            });
        }
        const promoBrandFilterEl = document.getElementById('promoBrandFilter');
        if (promoBrandFilterEl) {
            promoBrandFilterEl.addEventListener('change', () => {
                resetTabPage('promoitem');
                loadTab('promoitem');
            });
        }
        document.getElementById('promoTypeFilter')?.addEventListener('change', () => {
            resetTabPage('promoitem');
            loadTab('promoitem');
        });
        document.getElementById('promoScheduleFilter')?.addEventListener('change', () => {
            resetTabPage('promoitem');
            loadTab('promoitem');
        });
        document.getElementById('promoApprovalFilter')?.addEventListener('change', () => {
            resetTabPage('promoitem');
            loadTab('promoitem');
        });
        document.getElementById('promoActiveFilter')?.addEventListener('change', () => {
            resetTabPage('promoitem');
            loadTab('promoitem');
        });
        document.getElementById('promoSearch')?.addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('promoitem');
                loadTab('promoitem');
            }
        });
        document.getElementById('promoResetBtn')?.addEventListener('click', () => {
            document.getElementById('promoSearch').value = '';
            if (promoUnitFilterEl) promoUnitFilterEl.value = '';
            if (promoPartnerFilterEl) {
                promoPartnerFilterEl.value = (state.userRoleCode === 'PARTNER' && state.userPartnerId != null)
                    ? String(state.userPartnerId)
                    : '';
            }
            refreshPromoBrandFilterDropdown();
            if (promoBrandFilterEl) promoBrandFilterEl.value = '';
            document.getElementById('promoTypeFilter').value = '';
            const scheduleEl = document.getElementById('promoScheduleFilter');
            if (scheduleEl) scheduleEl.value = '';
            const approvalEl = document.getElementById('promoApprovalFilter');
            if (approvalEl) approvalEl.value = '';
            document.getElementById('promoActiveFilter').value = '';
            resetTabPage('promoitem');
            loadTab('promoitem');
        });
    }
});
