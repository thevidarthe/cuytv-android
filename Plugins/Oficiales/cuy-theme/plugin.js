// plugin.js - Plugin Theme Cuy TV
// Responsabilidad: SOLAMENTE cambia apariencia visual

Plugin = {};

Plugin.onLoad = function() {
  cinoplugin.log('Cuy TV Theme plugin loaded - API v35');

  // Door: theme.apply
  cinoplugin.registerDoor('theme.apply', {
    handler: async function(params) {
      try {
        await aplicarTheme(params);
        return { success: true, themeApplied: params };
      } catch (error) {
        cinoplugin.log('Error aplicarTheme: ' + error.message);
        return { success: false, error: error.message };
      }
    }
  });

  // Door: theme.getCurrent
  cinoplugin.registerDoor('theme.getCurrent', {
    handler: async function(params) {
      return obtenerThemeActual();
    }
  });

  cinoplugin.log('Cuy TV Theme plugin doors registered');
};

Plugin.onUnload = function() {
  cinoplugin.log('Cuy TV Theme plugin unloaded');
};

async function aplicarTheme(params) {
  try {
    await PreferencesManager.guardarTheme(params);
    await UIManager.actualizarTheme(params);
    return true;
  } catch (error) {
    cinoplugin.log('Error aplicarTheme: ' + error.message);
    return false;
  }
}

function obtenerThemeActual() {
  return PreferencesManager ? PreferencesManager.obtenerTheme() : temaDefectoCuyTV;
}

var temaDefectoCuyTV = {
  primaryColor: "#8B4513",
  secondaryColor: "#A0522D",
  backgroundColor: "#1A1A10",
  surfaceColor: "#25251F",
  onPrimary: "#FFFFFF",
  onSurface: "#E8E4DC",
  accentColor: "#D2691E",
  errorColor: "#FF6B6B",
  successColor: "#3CB371",
  warningColor: "#FFD35F"
};

module.exports = Plugin;
