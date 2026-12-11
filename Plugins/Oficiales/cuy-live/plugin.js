var channels = [
  {
    "id": "cuy-live:senal-colombia",
    "title": "Señal Colombia",
    "videoUrl": "https://streaming.rtvc.gov.co/TV_Senal_Colombia_live/smil:live.smil/playlist.m3u8",
    "kind": "live",
    "genre": "Cuy Live",
    "overview": "Televisión pública de Colombia · RTVC"
  },
  {
    "id": "cuy-live:canal-institucional",
    "title": "Canal Institucional",
    "videoUrl": "https://streaming.rtvc.gov.co/TV_CanalInstitucional_live/smil:live.smil/playlist.m3u8",
    "kind": "live",
    "genre": "Cuy Live",
    "overview": "Televisión pública de Colombia · RTVC"
  }
];
function channelById(params) { return channels.filter(function(channel) { return channel.id === params.channelId; })[0] || null; }
registerDoor("channels.list", function() { return channels; });
registerDoor("resolve.url", channelById);
registerDoor("channels.getEPG", function(p) { return {channelId:p.channelId, schedule:[]}; });
registerDoor("home.getRows", function() { return {rows:[{title:"Cuy Live",items:channels}]}; });
registerDoor("catalog.search", function(p) { return channels.filter(function(c) { return c.title.toLowerCase().indexOf(String(p.query || "").toLowerCase()) >= 0; }); });
