export const menuRegistry = {};

export function registerMenu(tabName, handler) {
    menuRegistry[tabName] = handler;
}

export function getMenuHandler(tabName) {
    return menuRegistry[tabName] || {};
}
