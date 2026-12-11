// plugin.js - Plugin Live Cuy TV
// Responsabilidad: PROVEE canales live, estructura para ExoPlayer

Plugin = {};

Plugin.onLoad = function() {
  cinoplugin.log('Cuy TV Live plugin loaded - API v35');

  // Door: channels.list
  cinoplugin.registerDoor('channels.list', {
    handler: async function(params) {
      return await getChannelsList();
    }
  });

  // Door: channels.getEPG
  cinoplugin.registerDoor('channels.getEPG', {
    handler: async function(params) {
      if (!params || !params.channelId) {
        return { schedule: [], channelId: null };
      }
      return await getEPG(params.channelId);
    }
  });

  // Door: resolve.url
  cinoplugin.registerDoor('resolve.url', {
    handler: async function(params) {
      if (!params || !params.channelId) {
        return null;
      }
      return await resolveChannelURL(params.channelId);
    }
  });

  // Job: health-check
  cinoplugin.registerJob('health-check', {
    label: "Verificación de salud del sistema",
    everyMin: 60,
    action: function() {
      verificarSaludSistema();
    }
  });

  cinoplugin.log('Cuy TV Live plugin doors registered');
};

Plugin.onUnload = function() {
  cinoplugin.log('Cuy TV Live plugin unloaded');
};

async function getChannelsList() {
  try {
    var response = await fetch(
      'https://api.cuytv.com/v1/live/channels',
      {
        headers: {
          'Authorization': 'Bearer ' + (await getAuthToken())
        }
      }
    );
    if (!response.ok) throw new Error('HTTP ' + response.status);
    return await response.json();
  } catch (error) {
    cinoplugin.log('Error getChannelsList: ' + error.message);
    return canalesFallbackLocal();
  }
}

async function getEPG(channelId) {
  try {
    var response = await fetch(
      'https://api.cuytv.com/v1/live/epg?channelId=' + channelId
    );
    if (!response.ok) throw new Error('HTTP ' + response.status);
    return await response.json();
  } catch (error) {
    cinoplugin.log('Error getEPG: ' + error.message);
    return { schedule: [], channelId: channelId };
  }
}

async function resolveChannelURL(channelId) {
  try {
    var channels = await getChannelsList();
    var channel = channels.find(function(c) { return c.id === channelId; });
    if (channel && channel.video) {
      return {
        title: channel.title,
        kind: "live",
        videoUrl: channel.video,
        poster: channel.poster,
        backdrop: channel.backdrop
      };
    }
    return null;
  } catch (error) {
    cinoplugin.log('Error resolveChannelURL: ' + error.message);
    return null;
  }
}

var canalesFallbackLocal = function() {
  return [
    {
      id: "deportes-cuy",
      title: "Deportes Cuy TV",
      poster: "https://cdn.cuytv.com/icons/deportes.png"
    }
  ];
};

async function getAuthToken() {
  return PreferencesManager ? PreferencesManager.obtenerAuthToken() : "";
}

function verificarSaludSistema() {
  cinoplugin.log('Verificando salud del sistema de canales...');
}

module.exports = Plugin;
