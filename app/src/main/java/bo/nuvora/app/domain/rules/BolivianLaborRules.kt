package bo.nuvora.app.domain.rules

import bo.nuvora.app.domain.models.LegalValidationStatus
import bo.nuvora.app.domain.models.PayrollRuleConfig
import bo.nuvora.app.domain.models.RuleParameter
import java.math.BigDecimal

object BolivianLaborRules {

    const val PARAM_SMN = "SMN_2026"
    const val PARAM_SIP_COTIZACION = "SIP_COTIZACION"
    const val PARAM_SIP_RIESGO_COMUN = "SIP_RIESGO_COMUN"
    const val PARAM_SIP_SOLIDARIO = "SIP_SOLIDARIO_ASEGURADO"
    const val PARAM_SIP_COMISION = "SIP_COMISION"
    const val PARAM_ANS_T1 = "ANS_TRAMO_1"
    const val PARAM_ANS_T2 = "ANS_TRAMO_2"
    const val PARAM_ANS_T3 = "ANS_TRAMO_3"
    const val PARAM_RCIVA_TASA = "RCIVA_ALICUOTA"
    const val PARAM_PATRONAL_CNS = "PATRONAL_CNS"
    const val PARAM_PATRONAL_RIESGO = "PATRONAL_RIESGO_PROFESIONAL"
    const val PARAM_PATRONAL_PROVIVIENDA = "PATRONAL_PROVIVIENDA"
    const val PARAM_PATRONAL_SOLIDARIO = "PATRONAL_SOLIDARIO"
    const val PARAM_PATRONAL_MINERO = "PATRONAL_MINERO"
    const val PARAM_HORAS_EXTRAS_DIURNAS = "HE_DIURNA_RECARGO"
    const val PARAM_PROVISION_AGUINALDO = "PROV_AGUINALDO"
    const val PARAM_PROVISION_INDEMNIZACION = "PROV_INDEMNIZACION"
    const val PARAM_HISTORICAL_1666 = "HIST_PROVISION_16_66"

    fun defaultRuleConfig(year: Int = 2026): PayrollRuleConfig {
        val baseConfig = PayrollRuleConfig(managementYear = year)
        return baseConfig.copy(parametersMetadata = buildParameters(baseConfig))
    }

    fun buildParameters(config: PayrollRuleConfig): List<RuleParameter> = listOf(
        RuleParameter(
            code = PARAM_SMN,
            name = "Salario Mínimo Nacional (SMN)",
            source = "Ministerio de Trabajo, Empleo y Previsión Social",
            norm = "Resolución Ministerial 088/26",
            article = "Disposición Primera",
            publicationDate = "2026-01-01",
            effectiveDate = "2026-01-01",
            taxBaseDescription = "Salario mínimo nacional vigente; base 1 SMN general / 3 SMN productiva (D.S. 23474)",
            percentageOrValue = config.smnAmount,
            isMonetaryValue = true,
            applicationConditions = "Obligatorio a nivel nacional desde el 1 de enero de 2026.",
            validationStatus = LegalValidationStatus.VERIFICADO,
            version = config.version
        ),
        RuleParameter(
            code = PARAM_SIP_COTIZACION,
            name = "SIP — Cotización mensual",
            source = "Gestora Pública / Gaceta Oficial",
            norm = "Ley N° 065 del Sistema Integral de Pensiones",
            article = "Art. 88",
            publicationDate = "2010-12-10",
            effectiveDate = "2010-12-10",
            taxBaseDescription = "Total Ganado cotizable",
            percentageOrValue = config.sipCotizacionPct,
            isMonetaryValue = false,
            applicationConditions = "Aporte laboral obligatorio del asegurado dependiente.",
            validationStatus = LegalValidationStatus.VERIFICADO,
            version = config.version
        ),
        RuleParameter(
            code = PARAM_SIP_RIESGO_COMUN,
            name = "SIP — Prima por riesgo común",
            source = "Gestora Pública / Gaceta Oficial",
            norm = "Ley N° 065 del Sistema Integral de Pensiones",
            article = "Art. 83 y Art. 88",
            publicationDate = "2010-12-10",
            effectiveDate = "2010-12-10",
            taxBaseDescription = "Total Ganado cotizable",
            percentageOrValue = config.sipRiesgoComunPct,
            isMonetaryValue = false,
            applicationConditions = "Cobertura de riesgo común para dependientes menores de 65 años.",
            validationStatus = LegalValidationStatus.VERIFICADO,
            version = config.version
        ),
        RuleParameter(
            code = PARAM_SIP_SOLIDARIO,
            name = "SIP — Aporte solidario del asegurado",
            source = "Gestora Pública / Gaceta Oficial",
            norm = "Ley N° 065 del Sistema Integral de Pensiones",
            article = "Art. 87",
            publicationDate = "2010-12-10",
            effectiveDate = "2010-12-10",
            taxBaseDescription = "Total Ganado cotizable",
            percentageOrValue = config.sipSolidarioAseguradoPct,
            isMonetaryValue = false,
            applicationConditions = "Aporte solidario ordinario al Fondo Solidario.",
            validationStatus = LegalValidationStatus.VERIFICADO,
            version = config.version
        ),
        RuleParameter(
            code = PARAM_SIP_COMISION,
            name = "SIP — Comisión Gestora Pública",
            source = "Gestora Pública / Gaceta Oficial",
            norm = "Ley N° 065 del Sistema Integral de Pensiones",
            article = "Art. 151",
            publicationDate = "2010-12-10",
            effectiveDate = "2010-12-10",
            taxBaseDescription = "Total Ganado cotizable",
            percentageOrValue = config.sipComisionPct,
            isMonetaryValue = false,
            applicationConditions = "Comisión de administración del sistema integral de pensiones.",
            validationStatus = LegalValidationStatus.VERIFICADO,
            version = config.version
        ),
        RuleParameter(
            code = PARAM_ANS_T1,
            name = "Aporte Nacional Solidario — Tramo > Bs 13.000",
            source = "Gaceta Oficial / Gestora Pública",
            norm = "Ley N° 065 y Ley N° 1582",
            article = "Escala Solidaria Actualizada",
            publicationDate = "2024-09-01",
            effectiveDate = "2024-09-01",
            taxBaseDescription = "Excedente sobre Bs 13.000 del Total Ganado",
            percentageOrValue = config.ansBracket1Pct,
            isMonetaryValue = false,
            applicationConditions = "Aplica cuando Total Ganado supera Bs 13.000.",
            validationStatus = LegalValidationStatus.VERIFICADO,
            version = config.version
        ),
        RuleParameter(
            code = PARAM_ANS_T2,
            name = "Aporte Nacional Solidario — Tramo > Bs 25.000",
            source = "Gaceta Oficial / Gestora Pública",
            norm = "Ley N° 065 y Ley N° 1582",
            article = "Escala Solidaria Actualizada",
            publicationDate = "2024-09-01",
            effectiveDate = "2024-09-01",
            taxBaseDescription = "Excedente sobre Bs 25.000 del Total Ganado",
            percentageOrValue = config.ansBracket2Pct,
            isMonetaryValue = false,
            applicationConditions = "Acumulativo al tramo 1 cuando Total Ganado supera Bs 25.000.",
            validationStatus = LegalValidationStatus.VERIFICADO,
            version = config.version
        ),
        RuleParameter(
            code = PARAM_ANS_T3,
            name = "Aporte Nacional Solidario — Tramo > Bs 35.000",
            source = "Gaceta Oficial / Gestora Pública",
            norm = "Ley N° 065 y Ley N° 1582",
            article = "Escala Solidaria Actualizada",
            publicationDate = "2024-09-01",
            effectiveDate = "2024-09-01",
            taxBaseDescription = "Excedente sobre Bs 35.000 del Total Ganado",
            percentageOrValue = config.ansBracket3Pct,
            isMonetaryValue = false,
            applicationConditions = "Acumulativo a tramos 1 y 2 cuando Total Ganado supera Bs 35.000.",
            validationStatus = LegalValidationStatus.VERIFICADO,
            version = config.version
        ),
        RuleParameter(
            code = PARAM_RCIVA_TASA,
            name = "RC-IVA Dependientes — Alícuota y mínimos",
            source = "Servicio de Impuestos Nacionales (SIN)",
            norm = "Ley N° 843 y D.S. 21531",
            article = "Título II RC-IVA / Planilla Tributaria",
            publicationDate = "1986-05-20",
            effectiveDate = "2026-01-01",
            taxBaseDescription = "Sueldo neto (Total Ganado - SIP - ANS) menos mínimo no imponible de 2 SMN",
            percentageOrValue = config.rcIvaRatePct,
            isMonetaryValue = false,
            applicationConditions = "Compensable con 13% de 1 SMN (Bs 429 en 2026), Formulario 110 y saldo anterior.",
            validationStatus = LegalValidationStatus.VERIFICADO,
            version = config.version
        ),
        RuleParameter(
            code = PARAM_PATRONAL_CNS,
            name = "Carga patronal — Seguro Social de Corto Plazo",
            source = "Caja Nacional de Salud / Código de Seguridad Social",
            norm = "Código de Seguridad Social y D.S. 21637",
            article = "Régimen de Corto Plazo",
            publicationDate = "1987-06-25",
            effectiveDate = "1987-06-25",
            taxBaseDescription = "Total Ganado del trabajador",
            percentageOrValue = config.employerCnsPct,
            isMonetaryValue = false,
            applicationConditions = "Aporte patronal obligatorio a ente gestor de salud.",
            validationStatus = LegalValidationStatus.VERIFICADO,
            version = config.version
        ),
        RuleParameter(
            code = PARAM_PATRONAL_RIESGO,
            name = "Carga patronal — Prima por riesgo profesional",
            source = "Gestora Pública",
            norm = "Ley N° 065",
            article = "Art. 84",
            publicationDate = "2010-12-10",
            effectiveDate = "2010-12-10",
            taxBaseDescription = "Total Ganado cotizable",
            percentageOrValue = config.employerRiesgoProfesionalPct,
            isMonetaryValue = false,
            applicationConditions = "A cargo exclusivo del empleador.",
            validationStatus = LegalValidationStatus.VERIFICADO,
            version = config.version
        ),
        RuleParameter(
            code = PARAM_PATRONAL_PROVIVIENDA,
            name = "Carga patronal — Fondo de Vivienda (Provivienda)",
            source = "Ministerio de Economía y Finanzas Públicas",
            norm = "D.S. 23261 / D.S. 25958",
            article = "Aporte Pro-Vivienda",
            publicationDate = "2000-10-21",
            effectiveDate = "2000-10-21",
            taxBaseDescription = "Total Ganado del trabajador",
            percentageOrValue = config.employerProviviendaPct,
            isMonetaryValue = false,
            applicationConditions = "Aporte patronal obligatorio del 2,00%.",
            validationStatus = LegalValidationStatus.VERIFICADO,
            version = config.version
        ),
        RuleParameter(
            code = PARAM_PATRONAL_SOLIDARIO,
            name = "Carga patronal — Aporte Patronal Solidario",
            source = "Gestora Pública",
            norm = "Ley N° 065 / Ley N° 1582",
            article = "Aporte Patronal Solidario",
            publicationDate = "2024-09-01",
            effectiveDate = "2024-09-01",
            taxBaseDescription = "Total Ganado cotizable",
            percentageOrValue = config.employerSolidarioPatronalPct,
            isMonetaryValue = false,
            applicationConditions = "Aporte solidario patronal vigente (3,50%).",
            validationStatus = LegalValidationStatus.VERIFICADO,
            version = config.version
        ),
        RuleParameter(
            code = PARAM_PATRONAL_MINERO,
            name = "Carga patronal — Aporte Solidario Minero-Metalúrgico",
            source = "Gestora Pública",
            norm = "Ley N° 065",
            article = "Art. 87 inc. d",
            publicationDate = "2010-12-10",
            effectiveDate = "2010-12-10",
            taxBaseDescription = "Total Ganado en sector minero-metalúrgico",
            percentageOrValue = config.employerMiningExtraPct,
            isMonetaryValue = false,
            applicationConditions = "Solo aplica a empleadores del sector minero-metalúrgico cuando está habilitado.",
            validationStatus = if (config.enableMiningExtraForMiningActivity) {
                LegalValidationStatus.VERIFICADO
            } else {
                LegalValidationStatus.NO_APLICABLE
            },
            version = config.version
        ),
        RuleParameter(
            code = PARAM_HORAS_EXTRAS_DIURNAS,
            name = "Horas extraordinarias diurnas",
            source = "Ministerio de Trabajo",
            norm = "Ley General del Trabajo",
            article = "Art. 55 (recargo 100%) y Art. 50 (límite)",
            publicationDate = "1942-12-08",
            effectiveDate = "1942-12-08",
            taxBaseDescription = "Valor hora ordinaria = Haber Básico / 30 / 8",
            percentageOrValue = BigDecimal("100.00"),
            isMonetaryValue = false,
            applicationConditions = "Jornada diurna ordinaria de 8 horas; modalidades nocturnas/feriados requieren revisión.",
            validationStatus = LegalValidationStatus.VERIFICADO,
            version = config.version
        ),
        RuleParameter(
            code = PARAM_PROVISION_AGUINALDO,
            name = "Provisión mensual — Aguinaldo de Navidad",
            source = "Ministerio de Trabajo",
            norm = "Ley de 18 de diciembre de 1944",
            article = "Art. 1 y reglamentación",
            publicationDate = "1944-12-18",
            effectiveDate = "1944-12-18",
            taxBaseDescription = "Base aplicable al aguinaldo / 12 (promedio 3 últimos meses para empleados)",
            percentageOrValue = BigDecimal("8.33"),
            isMonetaryValue = false,
            applicationConditions = "Estimación mensual 1/12 (8,3333...%).",
            validationStatus = LegalValidationStatus.VERIFICADO,
            version = config.version
        ),
        RuleParameter(
            code = PARAM_PROVISION_INDEMNIZACION,
            name = "Provisión mensual — Indemnización por tiempo de servicios",
            source = "Ministerio de Trabajo",
            norm = "Ley General del Trabajo y D.S. 110",
            article = "Art. 13 LGT / D.S. 110",
            publicationDate = "2009-05-01",
            effectiveDate = "2009-05-01",
            taxBaseDescription = "Total Ganado indemnizable / 12",
            percentageOrValue = BigDecimal("8.33"),
            isMonetaryValue = false,
            applicationConditions = "Estimación mensual 1/12 (8,3333...%).",
            validationStatus = LegalValidationStatus.VERIFICADO,
            version = config.version
        ),
        RuleParameter(
            code = PARAM_HISTORICAL_1666,
            name = "Referencia histórica combinada (16,66%)",
            source = "Registro histórico del ejercicio",
            norm = "Parámetro histórico informativo",
            article = "1/12 Aguinaldo + 1/12 Indemnización = 16,6666...% (16,67% redondeado)",
            publicationDate = "2026-01-01",
            effectiveDate = "2026-01-01",
            taxBaseDescription = "Solo informativo; el motor calcula Aguinaldo e Indemnización por separado.",
            percentageOrValue = config.historicalCombinedProvisionNotePct,
            isMonetaryValue = false,
            applicationConditions = "No se utiliza como tasa legal única.",
            validationStatus = LegalValidationStatus.NO_APLICABLE,
            version = config.version
        )
    )

    /**
     * D.S. 21060 Art. 60 seniority bonus percentage scale.
     */
    fun seniorityBonusPercentage(completedYears: Int): BigDecimal = when {
        completedYears < 2 -> BigDecimal("0.00")
        completedYears in 2..4 -> BigDecimal("5.00")
        completedYears in 5..7 -> BigDecimal("11.00")
        completedYears in 8..10 -> BigDecimal("18.00")
        completedYears in 11..14 -> BigDecimal("26.00")
        completedYears in 15..19 -> BigDecimal("34.00")
        completedYears in 20..24 -> BigDecimal("42.00")
        else -> BigDecimal("50.00")
    }

    /**
     * Annual vacation entitlement in business days per LGT Art. 44 / D.S. 17288.
     */
    fun vacationDaysEntitlement(completedYears: Int): Int = when {
        completedYears < 1 -> 0
        completedYears in 1..4 -> 15
        completedYears in 5..9 -> 20
        else -> 30
    }
}
