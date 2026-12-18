export const state = {
    currentTab: 'skus',
    currentRows: [],
    isAdmin: false,
    editingCrudMode: false,
    salesRangePicker: null,
    cachedPromoTargetOptions: null,
    allUnitsCache: [],
    allBrandsCache: [],
    allSitesCache: [],
    allRolesCache: [],
    tabPageState: {
        units: { page: 0, size: 15 },
        brands: { page: 0, size: 15 },
        skus: { page: 0, size: 25 },
        sites: { page: 0, size: 15 },
        terminals: { page: 0, size: 15 },
        users: { page: 0, size: 15 },
        salespersons: { page: 0, size: 15 },
        roles: { page: 0, size: 15 },
        promos: { page: 0, size: 15 },
        branchPrices: { page: 0, size: 15 },
        sales: { page: 0, size: 15 },
        auditLogs: { page: 0, size: 15 }
    }
};

export function resetTabPage(tab) {
    if (state.tabPageState[tab]) {
        state.tabPageState[tab].page = 0;
    }
}
