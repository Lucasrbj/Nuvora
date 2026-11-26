package bo.nuvora.app.domain.models

enum class WorkerType(val label: String) {
    EMPLEADO("Empleado"),
    OBRERO("Obrero")
}

enum class CompanyClassification(val label: String, val smnMultiplier: Int) {
    GENERAL("Empresa general (1 SMN)", 1),
    PRODUCTIVA("Empresa productiva — D.S. 23474 (3 SMN)", 3)
}

enum class EconomicActivity(val label: String) {
    COMERCIO_SERVICIOS("Comercio y Servicios"),
    INDUSTRIA_MANUFACTURA("Industria y Manufactura"),
    MINERIA_METALURGIA("Minería y Metalurgia"),
    CONSTRUCCION("Construcción"),
    SALUD_EDUCACION("Salud y Educación"),
    OTRA("Otra actividad económica")
}

enum class WorkShiftType(val label: String) {
    DIURNA_ORDINARIA("Jornada diurna ordinaria (8 h)"),
    NOCTURNA("Jornada nocturna"),
    MIXTA("Jornada mixta"),
    ESPECIAL("Modalidad especial")
}

enum class WorkerStatus(val label: String) {
    ACTIVO("Activo"),
    RETIRADO("Retirado")
}

enum class PeriodStatus(val label: String) {
    SIN_REGISTRO("Sin registro"),
    PENDIENTE("Pendiente"),
    CALCULADO("Calculado"),
    CERRADO("Cerrado")
}

enum class LegalValidationStatus(val label: String) {
    VERIFICADO("Verificado"),
    PROVISIONAL("Provisional"),
    REQUIERE_REVISION("Requiere revisión"),
    NO_APLICABLE("No aplicable")
}

enum class LineCategory(val label: String) {
    INGRESO("A. Ingresos del trabajador"),
    RETENCION_LABORAL("B. Retenciones laborales"),
    LIQUIDO_PAGABLE("C. Líquido pagable"),
    CARGA_PATRONAL("D. Cargas patronales"),
    PROVISION("E. Provisiones de beneficios sociales"),
    COSTO_EMPRESA("F. Costo total empresa")
}
