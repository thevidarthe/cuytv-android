registerDoor("social.postComment", function(p) {
    var text = String(p.text || "").trim();
    if (!p.itemId || !text || text.length > 500) return {success:false};
    return {success:true, text:text, itemId:p.itemId};
});
registerDoor("social.getFeed", function(p) { return {comments:p.comments || []}; });
registerDoor("social.likeContent", function(p) { return {liked:!p.liked}; });
registerDoor("identity.getState", function(p) { return {isAuthenticated:p.authenticated === true}; });
