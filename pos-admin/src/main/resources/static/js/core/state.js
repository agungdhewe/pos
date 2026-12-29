export const state = {
    currentTab: 'sku',
    currentRows: [],
    isAdmin: false,
    userRoleCode: '',
    userPartnerId: null,
    menuGroups: [],
    editingCrudMode: false,
    salesRangePicker: null,
    shiftRangePicker: null,
    cachedPromoTargetOptions: null,
    allUnitsCache: [],
    allPartnersCache: [],
    allBrandsCache: [],
    allSitesCache: [],
    allSitetypesCache: [],
    allSitegradesCache: [],
    allRolesCache: [],
    allPaymentMethodsCache: [],
    tabPageState: {
        unit: { page: 0, size: 15 },
        partner: { page: 0, size: 15 },
        brand: { page: 0, size: 15 },
        group: { page: 0, size: 15 },
        category: { page: 0, size: 15 },
        season: { page: 0, size: 15 },
        sku: { page: 0, size: 25 },
        site: { page: 0, size: 15 },
        sitetype: { page: 0, size: 15 },
        sitegrade: { page: 0, size: 15 },
        terminal: { page: 0, size: 15 },
        paymentmethod: { page: 0, size: 15 },
        binset: { page: 0, size: 15 },
        device: { page: 0, size: 15 },
        user: { page: 0, size: 15 },
        salesperson: { page: 0, size: 15 },
        customer: { page: 0, size: 15 },
        role: { page: 0, size: 15 },
        promoitem: { page: 0, size: 15 },
        promopayment: { page: 0, size: 15 },
        sitePrice: { page: 0, size: 15 },
        sales: { page: 0, size: 15 },
        shift: { page: 0, size: 15 },
        auditLog: { page: 0, size: 15 }
    }
};

export function resetTabPage(tab) {
    if (state.tabPageState[tab]) {
        state.tabPageState[tab].page = 0;
    }
}
