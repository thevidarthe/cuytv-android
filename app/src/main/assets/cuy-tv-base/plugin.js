var Plugin = {
    onLoad: function (catalog) {
        return {
            "home.getRows": function () {
                return [{ id: "cine-abierto", title: catalog.name, items: catalog.items }];
            },
            "catalog.search": function (params) {
                if (typeof params.query !== "string") {
                    throw new TypeError("Se requiere una consulta de texto");
                }
                var query = params.query.trim().toLowerCase();
                return catalog.items.filter(function (film) {
                    return film.title.toLowerCase().indexOf(query) !== -1 ||
                        film.genres.some(function (genre) {
                            return genre.toLowerCase().indexOf(query) !== -1;
                        });
                });
            }
        };
    }
};
