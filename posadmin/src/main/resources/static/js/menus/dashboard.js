import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';

registerMenu('dashboard', {
    renderCustom(content, d) {
        const cards = [
            { label: 'Unit Bisnis', val: d.totalUnits ?? 0, tab: 'units', color: 'dark', icon: 'bi-diagram-3' },
            { label: 'Brand', val: d.totalBrands ?? 0, tab: 'brands', color: 'danger', icon: 'bi-award' },
            { label: 'Master SKU', val: d.totalSkus, tab: 'skus', color: 'primary', icon: 'bi-box-seam' },
            { label: 'Cabang (Site)', val: d.totalSites, tab: 'sites', color: 'success', icon: 'bi-shop' },
            { label: 'Terminal', val: d.totalTerminals, tab: 'terminals', color: 'info', icon: 'bi-pc-display' },
            { label: 'Pengguna', val: d.totalUsers, tab: 'users', color: 'warning', icon: 'bi-people' },
            { label: 'Salesperson', val: d.totalSalespersons ?? 0, tab: 'salespersons', color: 'primary', icon: 'bi-person-badge' },
            { label: 'Promo', val: d.totalPromos, tab: 'promos', color: 'secondary', icon: 'bi-tags' }
        ];
        content.innerHTML = `
            <div class="p-3 p-lg-4">
                <div class="row g-3 mb-4">
                    <div class="col-md-6">
                        <div class="card border-0 shadow-sm h-100 bg-body-tertiary">
                            <div class="card-body d-flex align-items-center justify-content-between">
                                <div>
                                    <div class="text-body-secondary small fw-medium">Penjualan Hari Ini (Amount)</div>
                                    <div class="fs-2 fw-bold my-1">Rp ${Number(d.todaySalesAmount ?? 0).toLocaleString('id-ID')}</div>
                                    <div class="small text-body-secondary">
                                        Transaksi: <strong>${Number(d.todayTxCount ?? 0).toLocaleString('id-ID')}</strong>
                                        <span class="mx-2">|</span>
                                        Qty Terjual: <strong>${Number(d.todaySalesQty ?? 0).toLocaleString('id-ID')}</strong>
                                    </div>
                                </div>
                                <div class="rounded-3 p-3 bg-success-subtle text-success fs-3">
                                    <i class="bi bi-cash-stack"></i>
                                </div>
                            </div>
                        </div>
                    </div>
                    <div class="col-md-6">
                        <div class="card border-0 shadow-sm h-100 bg-body-tertiary">
                            <div class="card-body d-flex align-items-center justify-content-between">
                                <div>
                                    <div class="text-body-secondary small fw-medium">Status Terminal</div>
                                    <div class="fs-4 fw-bold my-1">
                                        <span class="text-success">${d.onlineTerminals ?? 0} Online</span>
                                        <span class="text-body-secondary mx-1">/</span>
                                        <span class="text-secondary">${d.offlineTerminals ?? 0} Offline</span>
                                    </div>
                                    <button class="btn btn-link btn-sm p-0 text-decoration-none dash-nav" data-tab="terminals">
                                        Lihat Terminal <i class="bi bi-arrow-right"></i>
                                    </button>
                                </div>
                                <div class="rounded-3 p-3 bg-info-subtle text-info fs-3">
                                    <i class="bi bi-pc-display"></i>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
                <div class="row g-3">${cards.map(c => `
                    <div class="col-sm-6 col-xl-4">
                        <div class="card border-0 shadow-sm h-100 bg-body-tertiary">
                            <div class="card-body d-flex align-items-center justify-content-between">
                                <div>
                                    <div class="text-body-secondary small fw-medium">${c.label}</div>
                                    <div class="fs-2 fw-bold my-1">${c.val ?? 0}</div>
                                    <button class="btn btn-link btn-sm p-0 text-decoration-none dash-nav" data-tab="${c.tab}">
                                        Kelola ${c.label} <i class="bi bi-arrow-right"></i>
                                    </button>
                                </div>
                                <div class="rounded-3 p-3 bg-${c.color}-subtle text-${c.color} fs-3">
                                    <i class="bi ${c.icon}"></i>
                                </div>
                            </div>
                        </div>
                    </div>`).join('')}
                </div>
            </div>`;
        content.querySelectorAll('.dash-nav').forEach(b => {
            b.addEventListener('click', () => loadTab(b.dataset.tab));
        });
    }
});
