package com.polo6r.launcher

data class VehicleModel(
    val id: String,
    val brand: String,
    val modelName: String,
    val subtitle: String,
    val category: String,
    val drawableResId: Int,
    val accentColor: Int
) {
    val fullTitle: String get() = "$brand  •  $modelName"
    val shortTitle: String get() = modelName
}

object VehicleCatalog {
    const val DEFAULT_VEHICLE_ID = "vw_polo_6r"

    val vehicles: List<VehicleModel> = listOf(
        // Volkswagen (17 iconic models)
        VehicleModel(
            id = "vw_polo_6r",
            brand = "VOLKSWAGEN",
            modelName = "Polo 6R",
            subtitle = "2009–2014 • R-Line / TDI",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_polo_6r,
            accentColor = 0xFF38BDF8.toInt()
        ),
        VehicleModel(
            id = "vw_polo_6c",
            brand = "VOLKSWAGEN",
            modelName = "Polo 6C",
            subtitle = "2014–2017 • Facelift TSI",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_polo_6c,
            accentColor = 0xFF60A5FA.toInt()
        ),
        VehicleModel(
            id = "vw_polo_aw",
            brand = "VOLKSWAGEN",
            modelName = "Polo AW GTI",
            subtitle = "2018+ • Polo 6 / TSI",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_polo_aw,
            accentColor = 0xFFEF4444.toInt()
        ),
        VehicleModel(
            id = "vw_golf_4",
            brand = "VOLKSWAGEN",
            modelName = "Golf 4",
            subtitle = "1997–2003 • 1.9 TDI / R32",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_golf_4,
            accentColor = 0xFF38BDF8.toInt()
        ),
        VehicleModel(
            id = "vw_golf_5",
            brand = "VOLKSWAGEN",
            modelName = "Golf 5 GTI",
            subtitle = "2003–2008 • GTI / 2.0 TDI",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_golf_5,
            accentColor = 0xFFEF4444.toInt()
        ),
        VehicleModel(
            id = "vw_golf_6",
            brand = "VOLKSWAGEN",
            modelName = "Golf 6",
            subtitle = "2008–2012 • 2.0 TDI",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_golf_6,
            accentColor = 0xFF38BDF8.toInt()
        ),
        VehicleModel(
            id = "vw_golf_7",
            brand = "VOLKSWAGEN",
            modelName = "Golf 7",
            subtitle = "2013–2019 • GTI / GTD",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_golf_7,
            accentColor = 0xFF3B82F6.toInt()
        ),
        VehicleModel(
            id = "vw_golf_8r",
            brand = "VOLKSWAGEN",
            modelName = "Golf 8 R",
            subtitle = "2020+ • 4Motion",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_golf_8r,
            accentColor = 0xFF2563EB.toInt()
        ),
        VehicleModel(
            id = "vw_passat_b7",
            brand = "VOLKSWAGEN",
            modelName = "Passat B7",
            subtitle = "2010–2015 • Berline TDI",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_passat_b7,
            accentColor = 0xFF60A5FA.toInt()
        ),
        VehicleModel(
            id = "vw_passat_b8",
            brand = "VOLKSWAGEN",
            modelName = "Passat B8",
            subtitle = "2015–2023 • Berline TDI",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_passat_b8,
            accentColor = 0xFF60A5FA.toInt()
        ),
        VehicleModel(
            id = "vw_arteon",
            brand = "VOLKSWAGEN",
            modelName = "Arteon R-Line",
            subtitle = "2017+ • Fastback 4Motion",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_arteon,
            accentColor = 0xFF38BDF8.toInt()
        ),
        VehicleModel(
            id = "vw_jetta",
            brand = "VOLKSWAGEN",
            modelName = "Jetta MK6",
            subtitle = "2011–2018 • GLI / TSI",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_jetta,
            accentColor = 0xFF60A5FA.toInt()
        ),
        VehicleModel(
            id = "vw_tiguan",
            brand = "VOLKSWAGEN",
            modelName = "Tiguan",
            subtitle = "2016–2023 • R-Line SUV",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_tiguan,
            accentColor = 0xFF38BDF8.toInt()
        ),
        VehicleModel(
            id = "vw_troc",
            brand = "VOLKSWAGEN",
            modelName = "T-Roc R",
            subtitle = "2017+ • Compact SUV",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_troc,
            accentColor = 0xFF38BDF8.toInt()
        ),
        VehicleModel(
            id = "vw_touareg",
            brand = "VOLKSWAGEN",
            modelName = "Touareg R-Line",
            subtitle = "2018+ • V6 TDI 4Motion",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_touareg,
            accentColor = 0xFF60A5FA.toInt()
        ),
        VehicleModel(
            id = "vw_scirocco",
            brand = "VOLKSWAGEN",
            modelName = "Scirocco R",
            subtitle = "2008–2017 • Coupé Sport",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_scirocco,
            accentColor = 0xFF38BDF8.toInt()
        ),
        VehicleModel(
            id = "vw_touran",
            brand = "VOLKSWAGEN",
            modelName = "Touran",
            subtitle = "2015+ • Monospace TDI",
            category = "Volkswagen",
            drawableResId = R.drawable.img_car_vw_touran,
            accentColor = 0xFF60A5FA.toInt()
        ),
        // SEAT
        VehicleModel(
            id = "seat_ibiza",
            brand = "SEAT",
            modelName = "Ibiza",
            subtitle = "2017+ • FR",
            category = "SEAT",
            drawableResId = R.drawable.img_car_seat_ibiza,
            accentColor = 0xFF60A5FA.toInt()
        ),
        VehicleModel(
            id = "seat_leon",
            brand = "SEAT",
            modelName = "Leon FR",
            subtitle = "2020+ • Full LED",
            category = "SEAT",
            drawableResId = R.drawable.img_car_seat_leon,
            accentColor = 0xFF38BDF8.toInt()
        ),
        // Audi
        VehicleModel(
            id = "audi_a1",
            brand = "AUDI",
            modelName = "A1 Sportback",
            subtitle = "2018+ • S-Line",
            category = "Audi",
            drawableResId = R.drawable.img_car_audi_a1,
            accentColor = 0xFF38BDF8.toInt()
        ),
        VehicleModel(
            id = "audi_a4",
            brand = "AUDI",
            modelName = "A4 S-Line",
            subtitle = "B9 • Berline TFSI / TDI",
            category = "Audi",
            drawableResId = R.drawable.img_car_audi_a4,
            accentColor = 0xFF60A5FA.toInt()
        ),
        VehicleModel(
            id = "audi_q3",
            brand = "AUDI",
            modelName = "Q3 S-Line",
            subtitle = "2019+ • SUV Quattro",
            category = "Audi",
            drawableResId = R.drawable.img_car_audi_q3,
            accentColor = 0xFF38BDF8.toInt()
        ),
        VehicleModel(
            id = "audi_rs3",
            brand = "AUDI",
            modelName = "RS3 Sportback",
            subtitle = "2021+ • Quattro",
            category = "Audi",
            drawableResId = R.drawable.img_car_audi_rs3,
            accentColor = 0xFF60A5FA.toInt()
        ),
        // Fiat
        VehicleModel(
            id = "fiat_500",
            brand = "FIAT",
            modelName = "Fiat 500",
            subtitle = "Icône Citadine • LED",
            category = "Fiat",
            drawableResId = R.drawable.img_car_fiat_500,
            accentColor = 0xFF38BDF8.toInt()
        ),
        VehicleModel(
            id = "fiat_tipo",
            brand = "FIAT",
            modelName = "Tipo Hatchback",
            subtitle = "2016+ • Multijet / Street",
            category = "Fiat",
            drawableResId = R.drawable.img_car_fiat_tipo,
            accentColor = 0xFF60A5FA.toInt()
        ),
        VehicleModel(
            id = "fiat_500x",
            brand = "FIAT",
            modelName = "500X Sport",
            subtitle = "2019+ • Crossover SUV",
            category = "Fiat",
            drawableResId = R.drawable.img_car_fiat_500x,
            accentColor = 0xFFEF4444.toInt()
        ),
        // Renault
        VehicleModel(
            id = "renault_clio",
            brand = "RENAULT",
            modelName = "Clio V",
            subtitle = "2019+ • RS Line / TCe",
            category = "Renault",
            drawableResId = R.drawable.img_car_renault_clio,
            accentColor = 0xFF38BDF8.toInt()
        ),
        VehicleModel(
            id = "renault_megane",
            brand = "RENAULT",
            modelName = "Mégane R.S.",
            subtitle = "2018+ • Renault Sport",
            category = "Renault",
            drawableResId = R.drawable.img_car_renault_megane,
            accentColor = 0xFF38BDF8.toInt()
        ),
        VehicleModel(
            id = "renault_captur",
            brand = "RENAULT",
            modelName = "Captur II",
            subtitle = "2020+ • Crossover E-Tech",
            category = "Renault",
            drawableResId = R.drawable.img_car_renault_captur,
            accentColor = 0xFF60A5FA.toInt()
        ),
        // Peugeot
        VehicleModel(
            id = "peugeot_208",
            brand = "PEUGEOT",
            modelName = "208 GT",
            subtitle = "2019+ • GT Line",
            category = "Peugeot",
            drawableResId = R.drawable.img_car_peugeot_208,
            accentColor = 0xFF2563EB.toInt()
        ),
        VehicleModel(
            id = "peugeot_308",
            brand = "PEUGEOT",
            modelName = "308 GT",
            subtitle = "2021+ • Full LED 3 Griffes",
            category = "Peugeot",
            drawableResId = R.drawable.img_car_peugeot_308,
            accentColor = 0xFF38BDF8.toInt()
        ),
        VehicleModel(
            id = "peugeot_3008",
            brand = "PEUGEOT",
            modelName = "3008 GT",
            subtitle = "SUV • PureTech / HDi",
            category = "Peugeot",
            drawableResId = R.drawable.img_car_peugeot_3008,
            accentColor = 0xFF60A5FA.toInt()
        ),
        // Mercedes-Benz
        VehicleModel(
            id = "merc_a45",
            brand = "MERCEDES-AMG",
            modelName = "Classe A45 S",
            subtitle = "W177 • 4MATIC+",
            category = "Mercedes",
            drawableResId = R.drawable.img_car_merc_a45,
            accentColor = 0xFF38BDF8.toInt()
        ),
        VehicleModel(
            id = "merc_c_class",
            brand = "MERCEDES-BENZ",
            modelName = "Classe C",
            subtitle = "W206 • AMG Line",
            category = "Mercedes",
            drawableResId = R.drawable.img_car_merc_c_class,
            accentColor = 0xFF60A5FA.toInt()
        ),
        VehicleModel(
            id = "merc_cla",
            brand = "MERCEDES-AMG",
            modelName = "CLA 35 Coupé",
            subtitle = "C118 • 4MATIC",
            category = "Mercedes",
            drawableResId = R.drawable.img_car_merc_cla,
            accentColor = 0xFF38BDF8.toInt()
        ),
        // Hyundai
        VehicleModel(
            id = "hyundai_i20",
            brand = "HYUNDAI",
            modelName = "i20 N-Line",
            subtitle = "2021+ • Signature LED",
            category = "Hyundai",
            drawableResId = R.drawable.img_car_hyundai_i20,
            accentColor = 0xFF38BDF8.toInt()
        ),
        VehicleModel(
            id = "hyundai_i30",
            brand = "HYUNDAI",
            modelName = "i30 N-Line",
            subtitle = "2019+ • Compacte Sport",
            category = "Hyundai",
            drawableResId = R.drawable.img_car_hyundai_i30,
            accentColor = 0xFF60A5FA.toInt()
        ),
        VehicleModel(
            id = "hyundai_tucson",
            brand = "HYUNDAI",
            modelName = "Tucson",
            subtitle = "2021+ • Parametric LED SUV",
            category = "Hyundai",
            drawableResId = R.drawable.img_car_hyundai_tucson,
            accentColor = 0xFF38BDF8.toInt()
        ),
        // BMW
        VehicleModel(
            id = "bmw_1series",
            brand = "BMW",
            modelName = "Série 1",
            subtitle = "F20 • M140i",
            category = "Autres Marques",
            drawableResId = R.drawable.img_car_bmw_1series,
            accentColor = 0xFF3B82F6.toInt()
        )
    )

    val categories: List<String> = listOf(
        "Tous",
        "Volkswagen",
        "Fiat",
        "Renault",
        "Peugeot",
        "Audi",
        "Mercedes",
        "Hyundai",
        "SEAT",
        "Autres Marques"
    )

    fun findById(id: String?): VehicleModel {
        return vehicles.firstOrNull { it.id == id } ?: vehicles.first()
    }
}
