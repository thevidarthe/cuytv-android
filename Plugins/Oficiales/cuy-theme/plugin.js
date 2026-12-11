var palettes = {Andino:{background:"#101C1B",surface:"#182A27"},Noche:{background:"#101222",surface:"#202440"}};
registerDoor("theme.apply", function(p) { return {success:!!palettes[p.name],name:p.name,palette:palettes[p.name] || null}; });
registerDoor("theme.getCurrent", function(p) { return palettes[p.name] || palettes.Andino; });
