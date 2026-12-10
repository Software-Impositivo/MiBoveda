package com.example.miboveda.features.ocr.parser

/**
 * Texto de 6 facturas reales, transcrito fila por fila como lo entrega [RowBuilder].
 * Los datos personales (nombre, cédula, dirección, últimos dígitos de tarjeta,
 * cuentas y nombres de cajeros) se reemplazaron por datos de prueba.
 *
 * Los QR son el contenido real decodificado de las fotos (D1 y OXXO).
 */
object InvoiceFixtures {

    val D1_EFECTIVO = """
        D1 SAS NIT900276962-1 Gran contribuyente y Agente
        retenedor de IVA Res.000200/24 TEL: 018000120201
        CL 45 20 34 BOGOTA DC
        CLIENTE: Consumidor Final C.C: 2222222222
        Generacion: 2026/10/16 14:01:25
        Validacion Dian: 2026-10-16 14:01:28
        #I CAN UM VALOR U CODIGO DESCRIPCION VALOR ID
        1 1 UN 8,500 7700304498253 GALLETA SANDW 8,500 A
        2 1 UN 5,400 7700304487684 BOCADILLO VEL 5,400 6
        3 1 UN 200 7700304077779 BOLSA RECICLA 200 A
        4 1 UN 2,750 7700304544059 AGUA CON GAS 2,750 A
        5 1 UN 3,750 7700304666638 LECHE DESLAC 3,750 5
        6 1 UN 3,650 7700304496617 MOGOLLA INTEG 3,650 6
        7 1 UN 3,650 7700304889600 MOGOLLA INTEG 3,650 6
        TOTAL 27,900
        FORMA DE PAGO: CONTADO - VALOR PAGADO 27,900
        EFECTIVO $ 100,000
        CAMBIO 72,100
        RESUMEN DE IMPUESTOS
        ID TOTAL BASE IVA
        6 = EXCLUIDO 12,700 12,700 0
        5 = EXENTO 3,750 3,750 0
        A = 19% 11,377 9,561 1,816
        26,011 1,816
        IMP. CONS BOLSAS P. 73
        ID. CLIENTE: undefined
        SISTEMA POS ARS DE: NCR COLOMBIA LTDA NIT 860.005.074-8
        FACTURADOR ELECTRONICO:E factura Cadena Nit 890.930.534
        ATENDIDO POR: CAJERO PRUEBA 036842
        NUM ART ENTREGADOS:7 TRX: 0581 02 4121
        Resolucion DIAN 18764094751601 de 20250624 Prefijo G4P7
        DE 56094 HASTA 1999999 Vigencia 18 Meses
        Factura Electronica de Venta G4P7172855
        CUFE 7d8eb7117fc4082bfcf36d5ff929e89f7ff4337b2f253b88ef
        635ad4219a545cb87a92bdae16ac5e7b67753dd853120
    """.trimIndent()

    const val D1_EFECTIVO_QR =
        "NumFac=G4P7172855\nFecFac=2026-10-16\nHorFac=14:01:28-05:00\nNitFac=900276962\n" +
            "DocAdq=2222222222\nValFac=26010.50\nValIva=1816.49\nValOtroIm=73.00\nValTotalFac=27899.99\n" +
            "CUFE=7d8eb7117fc4082bfcf36d5ff929e89f7ff4337b2f253b88efa635ad4219a545cb87a92bdae16ac5e7b67753dd853120\n" +
            "QRCode=https://catalogo-vpfe.dian.gov.co/document/searchqr?documentkey=" +
            "7d8eb7117fc4082bfcf36d5ff929e89f7ff4337b2f253b88efa635ad4219a545cb87a92bdae16ac5e7b67753dd853120"

    val UNAL_EQUIVALENTE = """
        UNIVERSIDAD NACIONAL DE COLOMBIA
        Este documento es equivalente a la
        factura D.R.1625/2016 Art. 1.6.1.4.39 .
        Universidad Nacional De Colombia
        NIT: 899999063-3
        CRA 30# 45 03 ED 210
        Sede : Facultad Odontologia
        Teléfono(s): 3165000
        E-mail: tefaod_fobog@unal.edu.co
        Documento Equivalente No.: 73910
        Ciudad : Bogota Fecha: 16/10/2026 10:14 am
        Cajero: CAJERO PRUEBA
        NIT/Cédula:1010101010
        Cliente: PERSONA DE PRUEBA
        Descripción Cantidad Total
        202015 PANORAMICA ESTANDAR
        1 30,000
        Subtotal: 30,000
        Total: 30,000
        Somos Grandes conribuyentes
        (Resol DIAN 7714 Del 16 Diciembre
        de 1996), no somos responsable de
        IVA (Art. 92de la ley 30 de 1992),
        Somos Institucion educativa superior
        no contribuyente del impuesto de renta,
        segun el articulo 22, 23 y 598 del E.T.
        Favor abstenerse de efectuar retenciones
        en la fuente .
        FORMAS DE PAGO
        EFECTIVO 30,000
        Recibido: 50,000
        Cambio: 20,000
        GRACIAS POR SU VISITA
        VUELVA PRONTO
    """.trimIndent()

    val D1_PAPEL_TARJETA = """
        D1 SAS NIT900276962-1 Gran contribuyente y Agente
        retenedor de IVA Res.000200/24 TEL: 018000120201
        CL 9 17 25 AGUAZUL
        CLIENTE: Consumidor Final C.C: 2222222222
        Generacion: 2026/11/16 16:13:02
        #I CAN UM VALOR U CODIGO DESCRIPCION VALOR ID
        1 2 UN 2,650 7700304371877 SEDA DENTAL B 5,300 A
        2 1 UN 10,850 7700304038718 DETERGENTE MU 10,850 A
        TOTAL 16,150
        FORMA DE PAGO: CONTADO - VALOR PAGADO 16,150
        TARJ CRE/DEB $ 16,150
        TARJ:0000 Recibo:003830 RRN:006748
        Apro:8PBWF3
        CAMBIO 0
        RESUMEN DE IMPUESTOS
        ID TOTAL BASE IVA
        A = 19% 16,150 13,572 2,578
        13,572 2,578
        ID. CLIENTE: undefined
        SISTEMA POS ARS DE: NCR COLOMBIA LTDA NIT 860.005.074-8
        FACTURADOR ELECTRONICO:E factura Cadena Nit 890.930.534
        ATENDIDO POR: CAJERO PRUEBA 918941
        NUM ART ENTREGADOS:3 TRX: 1060 02 9458
        Resolucion DIAN 18764114586043 de 20260826 Prefijo 13ET
        DE 58133 HASTA 1999999 Vigencia 18 Meses
        Factura Talonario Papel 13ET61831
    """.trimIndent()

    val OXXO_TARJETA = """
        FACTURA ELECTRONICA DE VENTA 27BR 619475
        CADENA COMERCIAL OXXO COLOMBIA S.A.S
        9002365207 Cra 19 # 89-21 Bogotá D.C
        CALLE 45 DOG
        CAJA: 2 Folio Venta: 024928
        CLIENTE:consumidor final
        CEDULA DE CIUDADANIA 222222222222
        Carrera 24 # 45 B - 45
        FECHA Y HORA DE GENERACION: 11/11/2026 20:42
        FECHA Y HORA DE EXPEDICION: 11/11/2026 20:42
        DESCRIPCION CANT. VALOR
        CHOCOSO 65GR 2.0 5,800 S
        ENE MONSTER PA 473ML 1.0 9,950 S
        GAL OREO GOL 108G 1.0 4,100 S
        TOTAL DE VENTA: 19,850
        TOTAL DE ARTICULOS: 4
        *** TU AHORRO FUE: $ 0 ***
        DIECINUEVEMIL OCHOCIENTOS CINCUENTA PESOS 00/100 M.N.
        TARJETA: 19,850
        FORMA DE PAGO: CONTADO
        TARIFA BASE IMP. TOTAL
        S=IVA_19 16,680 3,170 19,850
        TOTAL: 16,680 3,170 19,850
        EN ESTE RESUMEN DE IMPUESTO NO ESTAN INMERSOS LOS
        BIENES EXCLUIDOS DE IVA
        RESOLUCION DIAN No. 18764103711297
        DEL 26/12/2025 AL 26/12/2026
        RANGO AUT: 27BR 400399 - 5000000
        GRANDES CONTRIBUYENTES RESOLUCION 200 DEL 27/12/2024
        SOMOS AGENTES RETENEDORES DE IVA E ICA
        GRAN CONTRIB ICA BOGOTA DDDI-023769 19/11/2021.
        atencionclientes.colombia@oxxo.com TEL:018000180053
        CUFE: a862abed0ccb54daa470006a8f6bf66d76b8133ae150ea0816
        d130a5faf0c08b48099a5b8948c5b8013419f7eafc4d8b
        PROVEEDOR TECNOLOGICO:DISPAPELES S.A.S NIT:860.028.580-2
        SOFTWARE: FACT E
    """.trimIndent()

    const val OXXO_QR =
        "https://catalogo-vpfe.dian.gov.co/document/searchqr?documentkey=" +
            "a862abed0ccb54daa470006a8f6bf66d76b8133ae150ee0816d130a5faf0c08b48099a5b8948c5b8013419f7eafc4d8b"

    val D1_TARJETA = """
        D1 SAS NIT900276962-1 Gran contribuyente y Agente
        retenedor de IVA Res.000200/24 TEL: 018000120201
        CL 45 20 34 BOGOTA DC
        CLIENTE: Consumidor Final C.C: 2222222222
        Generacion: 2026/11/22 19:12:25
        Validacion Dian: 2026-11-22 19:12:28
        #I CAN UM VALOR U CODIGO DESCRIPCION VALOR ID
        1 1 UN 6,490 7702535018675 GASEOSA COCA 6,490 A
        2 1 UN 3,900 7700304924462 SUAVIZANTE BO 3,900 A
        3 2 UN 2,950 7700304274529 PAPEL HIGIENI 5,900 A
        4 1 UN 2,490 7700304407453 COPITOS LITTL 2,490 A
        5 1 UN 3,990 7700304928064 MINI CROISSAN 3,990 6
        6 1 UN 200 7700304077779 BOLSA RECICLA 200 A
        TOTAL 22,970
        FORMA DE PAGO: CONTADO - VALOR PAGADO 22,970
        TARJ CRE/DEB $ 22,970
        TARJ:0000 Recibo:128868 RRN:176296
        Apro:CBIAGU
        CAMBIO 0
        RESUMEN DE IMPUESTOS
        ID TOTAL BASE IVA
        6 = EXCLUIDO 3,990 3,990 0
        A = 19% 18,907 15,888 3,019
        19,878 3,019
        IMP. CONS BOLSAS P. 73
        ID. CLIENTE: undefined
        SISTEMA POS ARS DE: NCR COLOMBIA LTDA NIT 860.005.074-8
        FACTURADOR ELECTRONICO:E factura Cadena Nit 890.930.534
        ATENDIDO POR: CAJERO PRUEBA 511953
        NUM ART ENTREGADOS:7 TRX: 0581 01 2349
        Resolucion DIAN 18764094751601 de 20250624 Prefijo G4P6
        DE 120972 HASTA 1999999 Vigencia 18 Meses
        Factura Electronica de Venta G4P6216713
        CUFE 251ae7f3c1ffd6698a59fc0f0c5e89a06ce56c0747c0e1dbee
        8e87134ae8a9c0c86b0facb062b3ce7ba4aeb6d827624
    """.trimIndent()

    const val D1_TARJETA_QR =
        "NumFac=G4P6216713\nFecFac=2026-11-22\nHorFac=19:12:28-05:00\nNitFac=900276962\n" +
            "DocAdq=2222222222\nValFac=19878.23\nValIva=3018.77\nValOtroIm=73.00\nValTotalFac=22970.00\n" +
            "CUFE=251ae7f3c1ffd6698a59fc0f0c5e89a06ce56c0747c0e1dbee28e87134ae8a9c0c86b0facb062b3ce7ba4aeb6d827624\n" +
            "QRCode=https://catalogo-vpfe.dian.gov.co/document/searchqr?documentkey=" +
            "251ae7f3c1ffd6698a59fc0f0c5e89a06ce56c0747c0e1dbee28e87134ae8a9c0c86b0facb062b3ce7ba4aeb6d827624"

    val CARTA_ELECTRONICA_ID = """
        I+D
        ELECTRONICA I+D S.A.S.
        CL 48D # 65A - 35
        MEDELLIN - COLOMBIA
        NIT: 900034424-0
        PERSONA DE PRUEBA
        Calle 1 # 2 - 3
        Bogotá 111311
        Colombia
        NIT: 1010101010 Sales Invoice FEOD151695
        Fecha de factura Fecha de vencimiento Orden de compra
        25/11/2026 25/11/2026 S212943
        NÚMERO DE LÍNEA CÓDIGO Y DESCRIPCIÓN CANTIDAD PRECIO UNITARIO IMPUESTOS IMPORTE
        1 [ADAF-5580] Adafruit MAX17048 Indicador 1,00 29.559,00 19% IVA $ 29.559,00
        de combustible LiPoly / Lilon y Monitor de Unidades
        bateria - STEMMA JST PH & QT / Qwiic
        2 [Transportadora] Transportadora 1,00 16.600,00 19% IVA $ 16.600,00
        Transportadora Unidades
        Plazo de pago: Pago Contado
        Importe base $ 46.159,00
        Método de pago: Instrumento no definido IVA 19% $ 8.770,21
        Origen: S212943 Total $ 54.929,21
        Comunicación de pago: FEOD151695 Pagado el 25/11/2026 $ 54.929,21
        En la cuenta: 00000000000 - Bancolombia Ahorros
        A nombre de ELECTRONICA I+D S.A.S Importe adeudado $ 0,00
        Términos y condiciones:
        https://www.didacticaselectronicas.com/terminos-y-condiciones
    """.trimIndent()
}
