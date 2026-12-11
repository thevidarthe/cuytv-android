// plugin.js - Plugin Social Cuy TV
// Responsabilidad: PROVEE features sociales, NO contenido TV

Plugin = {};

Plugin.onLoad = function() {
  cinoplugin.log('Cuy TV Social plugin loaded - API v35');

  // Door: social.postComment
  cinoplugin.registerDoor('social.postComment', {
    handler: async function(params) {
      if (!params || !params.itemId || !params.text) {
        return { success: false, error: "itemId y texto son obligatorios" };
      }
      return await postCommentToBackend(params.itemId, params.text, params.rating);
    }
  });

  // Door: social.getFeed
  cinoplugin.registerDoor('social.getFeed', {
    handler: async function(params) {
      var page = params && params.page ? params.page : 1;
      var perPage = params && params.perPage ? params.perPage : 20;
      return await getCommentsFeed(page, perPage);
    }
  });

  // Door: social.likeContent
  cinoplugin.registerDoor('social.likeContent', {
    handler: async function(params) {
      if (!params || !params.itemId) {
        return { liked: false, success: false };
      }
      return await likeContent(params.itemId);
    }
  });

  // Door: identity.getState
  cinoplugin.registerDoor('identity.getState', {
    handler: async function(params) {
      return getIdentityState();
    }
  });

  // Job: social-sync
  cinoplugin.registerJob('social-sync', {
    label: "Sincronización de interacciones",
    everyMin: 60,
    action: function() {
      sincronizarInteraccionesLocales();
    }
  });

  cinoplugin.log('Cuy TV Social plugin doors registered');
};

Plugin.onUnload = function() {
  cinoplugin.log('Cuy TV Social plugin unloaded');
};

async function postCommentToBackend(itemId, text, rating) {
  try {
    var response = await fetch(
      'https://api.cuytv.com/v1/social/comments',
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': 'Bearer ' + (await getAuthToken())
        },
        body: JSON.stringify({ itemId: itemId, text: text, rating: rating || null })
      }
    );
    if (!response.ok) throw new Error('HTTP ' + response.status);
    var data = await response.json();
    return { commentId: data.id, success: true };
  } catch (error) {
    cinoplugin.log('Error postCommentToBackend: ' + error.message);
    return { success: false, error: error.message };
  }
}

async function getCommentsFeed(page, perPage) {
  try {
    var response = await fetch(
      'https://api.cuytv.com/v1/social/comments?page=' + page + '&perPage=' + perPage,
      {
        headers: {
          'Authorization': 'Bearer ' + (await getAuthToken())
        }
      }
    );
    if (!response.ok) throw new Error('HTTP ' + response.status);
    return await response.json();
  } catch (error) {
    cinoplugin.log('Error getCommentsFeed: ' + error.message);
    return { comments: [], hasMore: false };
  }
}

async function likeContent(itemId) {
  try {
    var response = await fetch(
      'https://api.cuytv.com/v1/social/like',
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': 'Bearer ' + (await getAuthToken())
        },
        body: JSON.stringify({ itemId: itemId })
      }
    );
    if (!response.ok) throw new Error('HTTP ' + response.status);
    var data = await response.json();
    return { liked: data.liked, success: true };
  } catch (error) {
    cinoplugin.log('Error likeContent: ' + error.message);
    return { liked: false, success: false };
  }
}

async function getIdentityState() {
  return {
    type: PreferencesManager ? PreferencesManager.obtenerTipoIdentity() : "anonymous",
    userId: PreferencesManager ? PreferencesManager.obtenerUserId() : null,
    isAuthenticated: PreferencesManager ? PreferencesManager.estaAutenticado() : false
  };
}

async function getAuthToken() {
  return PreferencesManager ? PreferencesManager.obtenerAuthToken() : "";
}

function sincronizarInteraccionesLocales() {
  cinoplugin.log('Sincronizando interacciones sociales...');
}

module.exports = Plugin;
