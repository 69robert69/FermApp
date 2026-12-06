package com.fermapp.api.domain.report

import com.fermapp.api.common.util.Js
import com.fermapp.api.domain.crops.Crops
import com.fermapp.api.domain.economics.EconomicModels.EconomicCategory
import com.fermapp.api.domain.economics.EconomicModels.FarmEconomics
import com.fermapp.api.domain.economics.EconomicModels.FarmParcelEconomics
import com.fermapp.api.domain.economics.Economics
import com.fermapp.api.domain.economics.Money
import com.fermapp.api.domain.fieldstatus.FieldStatusRules
import com.fermapp.api.domain.fieldstatus.FieldStatusRules.FieldState
import com.fermapp.api.domain.fieldstatus.FieldStatusRules.FieldStatus
import com.fermapp.api.domain.fieldstatus.FieldStatusRules.FieldTask
import com.fermapp.api.domain.model.CropCode
import com.fermapp.api.domain.report.ReportTable.Chart
import com.fermapp.api.domain.report.ReportTable.Column
import com.fermapp.api.domain.economics.EconomicModels.EconomicGroup
import com.fermapp.api.domain.report.ReportTable.Point
import com.fermapp.api.domain.report.ReportTable.Section
import com.fermapp.api.domain.report.ReportTable.SummaryItem
import com.fermapp.api.domain.sumOfDoubles
import com.fermapp.api.domain.tillage.Tillage
import com.fermapp.api.domain.tillage.Tillage.TillageSystem
import java.time.Instant
import java.util.function.Function
import kotlin.math.abs
import kotlin.math.min

/**
 * Report tables shared by the server and the phone, so a report has the same columns,
 * totals, chart and summary whichever backend produced it (reportBuilders.ts).
 *
 * Row values keep the boxed types of the Java version (Integer for counts, Double for
 * measures), because the PDF and Excel writers format them by type.
 */
object ReportBuilders {

    @JvmRecord
    data class ReportParcel(
        val id: String,
        val name: String?,
        val code: String?,
        val areaHa: Double,
        val locality: String?,
        val crop: CropCode?,
        val tillage: TillageSystem?,
    )

    @JvmRecord
    data class ReportRun(
        val parcelId: String?,
        val machineId: String?,
        val type: String?,
        val status: String?,
        val areaHa: Double,
        val percent: Double,
        val hours: Double,
        val fuelL: Double?,
        val startedAt: String,
    )

    @JvmRecord
    data class ReportMachine(val id: String, val name: String?, val type: String?, val operatorName: String?)

    @JvmRecord
    data class ReportSeason(val parcelId: String?, val crop: CropCode, val yieldT: Double?)

    private val MACHINE_TYPES = mapOf(
        "TRACTOR" to "Tractor", "COMBINE" to "Combine", "SPRAYER" to "Sprayer", "SEEDER" to "Seed drill",
        "DISC" to "Disc", "CULTIVATOR" to "Cultivator", "SUBSOILER" to "Subsoiler", "TRAILER" to "Trailer",
    )

    private fun round(value: Double): Double = Js.round(value, 2)

    private fun numberOf(value: Any?): Double = (value as? Number)?.toDouble() ?: 0.0

    private fun isActive(run: ReportRun) = (run.status == "RUNNING" || run.status == "PAUSED") && run.percent < 100

    private fun row(vararg pairs: Pair<String, Any?>): MutableMap<String, Any?> = linkedMapOf(*pairs)

    private fun List<Map<String, Any?>>.total(key: String): Double = sumOfDoubles { numberOf(it[key]) }

    private fun workedArea(run: ReportRun): Double = run.areaHa * min(100.0, run.percent) / 100

    private fun statusOf(parcel: ReportParcel, tasks: List<FieldTask>, runs: List<ReportRun>, now: Instant): FieldStatus =
        FieldStatusRules.fieldStatus(
            tasks.filter { parcel.id == it.parcelId },
            runs.count { it.parcelId == parcel.id && isActive(it) },
            now,
        )

    // ------------------------------------------------------------------ sections

    /** A section with one bar chart, or null when no bar has a value. */
    @JvmStatic
    fun chartSection(title: String, points: List<Point>, money: Boolean = false, unit: String? = null): Section? {
        val shown = points.filter { it.value.isFinite() && it.value != 0.0 }
        if (shown.isEmpty()) return null
        return Section(title, Chart(title, null, null, shown, if (money) true else null, unit))
    }

    /** Points from economic groups (by parcel, crop or tillage), skipping groups without a value. */
    @JvmStatic
    fun groupPoints(groups: List<EconomicGroup>, value: (EconomicGroup) -> Double?): List<Point> =
        groups.mapNotNull { group -> value(group)?.let { Point(group.label ?: "-", Js.round(it, 2)) } }

    /** The best known profit per hectare of a group: actual where recorded, otherwise expected. */
    @JvmStatic
    fun profitPerHa(group: EconomicGroup): Double? = group.actualProfitPerHa ?: group.expectedProfitPerHa

    /** A table of cost and profit per economic group. */
    @JvmStatic
    fun groupTableSection(title: String, firstLabel: String, groups: List<EconomicGroup>): Section? {
        if (groups.isEmpty()) return null
        return Section(
            title,
            columns = listOf(
                Column.text("group", firstLabel, 1.4), Column.number("area", "ha", 0.6), Column.money("cost", "Cost", 0.9),
                Column.money("costPerHa", "Cost/ha", 0.8), Column.number("fuelPerHa", "Diesel l/ha", 0.8),
                Column.money("profitPerHa", "Profit/ha", 0.8), Column.money("profit", "Profit", 0.9),
            ),
            rows = groups.map { group ->
                row(
                    "group" to group.label,
                    "area" to round(group.areaHa),
                    "cost" to round(group.cost),
                    "costPerHa" to round(group.costPerHa),
                    "fuelPerHa" to Js.round(group.fuelLPerHa, 1),
                    "profitPerHa" to profitPerHa(group)?.let(::round),
                    "profit" to (group.actualProfit ?: group.expectedProfit)?.let(::round),
                )
            },
        )
    }

    /**
     * Plain-language findings about the farm's costs and profit, the ones the financial
     * dashboard shows: the heaviest cost, the spread between parcels, the best and the losing
     * fields and crops, and the most efficient tillage.
     */
    @JvmStatic
    fun economicFindings(economics: FarmEconomics): List<String> {
        val notes = mutableListOf<String>()
        if (economics.cost <= 0) {
            notes += "No costs are recorded for this year yet. Add field work, inputs and expenses to see the cost analysis."
            return notes
        }
        val top = economics.byCategory.filterValues { it > 0 }.maxByOrNull { it.value }
        if (top != null) {
            val share = Math.round(top.value / economics.cost * 100)
            notes += "${Economics.LABELS[top.key]} is the largest cost: ${Money.formatEuro(top.value, 0)}, $share% of the ${Money.formatEuro(economics.cost, 0)} total."
        }
        val costed = economics.byParcel.filter { it.areaHa > 0 && it.cost > 0 }
        if (costed.size >= 2) {
            val dearest = costed.maxBy { it.costPerHa }
            val cheapest = costed.minBy { it.costPerHa }
            if (dearest.costPerHa > cheapest.costPerHa * 1.2) {
                notes += "${dearest.label} costs ${Money.formatEuro(dearest.costPerHa, 0)}/ha, against ${Money.formatEuro(cheapest.costPerHa, 0)}/ha on ${cheapest.label}: check its operations and inputs."
            }
        }
        economics.mostProfitableParcel?.let { best ->
            profitPerHa(best)?.takeIf { it > 0 }?.let { notes += "The most profitable field is ${best.label}, at ${Money.formatEuro(it, 0)}/ha." }
        }
        economics.mostProfitableCrop?.let { best ->
            profitPerHa(best)?.takeIf { it > 0 }?.let { notes += "The most profitable crop is ${best.label}, at ${Money.formatEuro(it, 0)}/ha." }
        }
        val losing = economics.byParcel.filter { (profitPerHa(it) ?: 0.0) < 0 }
        if (losing.isNotEmpty()) {
            notes += "Losing money: " + losing.joinToString(", ") { "${it.label} (${Money.formatEuro(profitPerHa(it), 0)}/ha)" } + "."
        }
        economics.mostEfficientTillage?.takeIf { economics.byTillage.size >= 2 }?.let {
            notes += "${it.label} is the cheapest tillage technology on this farm, at ${Money.formatEuro(it.costPerHa, 0)}/ha."
        }
        if (economics.profitPerHa == null) {
            notes += "Enter the expected yield and price in each parcel's economic analysis to see the profit."
        }
        return notes
    }

    @JvmStatic
    fun parcelsReport(year: Int, parcels: List<ReportParcel>, tasks: List<FieldTask>, runs: List<ReportRun>, now: Instant): ReportTable {
        val rows = parcels.map { parcel ->
            val status = statusOf(parcel, tasks, runs, now)
            row(
                "parcel" to parcel.name,
                "code" to parcel.code,
                "area" to round(parcel.areaHa),
                "crop" to (parcel.crop?.let(Crops::name) ?: ""),
                "tillage" to (parcel.tillage?.let { Tillage.profile(it).badge } ?: ""),
                "status" to FieldStatusRules.LABELS[status.state],
                "open" to status.pending + status.later,
                "overdue" to status.overdue,
                "completion" to status.completionScore,
            )
        }
        val scored = rows.filter { it["completion"] != null }
        val totalArea = rows.total("area")
        return ReportTable(
            "Parcels", "Year $year",
            listOf(
                Column.text("parcel", "Parcel", 1.4), Column.text("code", "Code", 0.7), Column.number("area", "ha", 0.6),
                Column.text("crop", "Crop", 0.9), Column.text("tillage", "Tillage", 0.7), Column.text("status", "Status", 1.1),
                Column.number("open", "Open tasks", 0.7), Column.number("overdue", "Overdue", 0.7),
                Column.number("completion", "Completion %", 0.8),
            ),
            rows,
            row("area" to round(totalArea), "open" to rows.total("open"), "overdue" to rows.total("overdue")),
            "landscape",
            Chart("Area by parcel", "parcel", "area", null, null, "ha"),
            listOf(
                SummaryItem("Parcels", rows.size.toString()),
                SummaryItem("Total area", Js.num(Js.round(totalArea, 1)) + " ha"),
                SummaryItem(
                    "Average completion",
                    if (scored.isEmpty()) "-" else "${Math.round(scored.total("completion") / scored.size)}%",
                ),
                SummaryItem("With overdue work", rows.count { numberOf(it["overdue"]) > 0 }.toString()),
            ),
            sections = listOfNotNull(
                chartSection(
                    "Parcels by status",
                    rows.groupingBy { it["status"]?.toString() ?: "-" }.eachCount().map { (status, count) -> Point(status, count.toDouble()) },
                ),
                chartSection(
                    "Area by crop",
                    parcels.groupBy { it.crop?.let(Crops::name) ?: "No crop" }
                        .map { (crop, items) -> Point(crop, round(items.sumOfDoubles { it.areaHa })) },
                    unit = "ha",
                ),
            ),
        )
    }

    @JvmStatic
    fun machinesReport(year: Int, machines: List<ReportMachine>, runs: List<ReportRun>, parcelName: Function<String?, String>): ReportTable {
        val yearPrefix = year.toString()
        val rows = machines.map { machine ->
            val own = runs.filter { machine.id == it.machineId && it.startedAt.startsWith(yearPrefix) && it.status != "CANCELLED" }
            val active = own.firstOrNull(::isActive)
            row(
                "machine" to machine.name,
                "type" to (MACHINE_TYPES[machine.type] ?: machine.type),
                "operator" to (machine.operatorName ?: ""),
                "operations" to own.size,
                "hours" to Js.round(own.sumOfDoubles { it.hours }, 1),
                "area" to Js.round(own.sumOfDoubles(::workedArea), 1),
                "fuel" to Js.round(own.sumOfDoubles { it.fuelL ?: 0.0 }),
                "status" to if (active != null) "Working, " + parcelName.apply(active.parcelId) else "Available",
            )
        }
        val hours = Js.round(rows.total("hours"), 1)
        val fuel = rows.total("fuel")
        return ReportTable(
            "Machines", "Year $year",
            listOf(
                Column.text("machine", "Machine", 1.4), Column.text("type", "Type", 0.9), Column.text("operator", "Operator", 1.1),
                Column.number("operations", "Operations", 0.8), Column.number("hours", "Hours", 0.7),
                Column.number("area", "Area (ha)", 0.8), Column.number("fuel", "Diesel (l)", 0.8), Column.text("status", "Status", 1.3),
            ),
            rows,
            row(
                "operations" to rows.total("operations"), "hours" to hours,
                "area" to Js.round(rows.total("area"), 1), "fuel" to fuel,
            ),
            "landscape",
            Chart("Working hours by machine", "machine", "hours", null, null, "h"),
            listOf(
                SummaryItem("Machines", rows.size.toString()),
                SummaryItem("Working now", rows.count { it["status"] != "Available" }.toString()),
                SummaryItem("Hours worked", Js.num(Js.round(rows.total("hours"), 0)) + " h"),
                SummaryItem("Diesel", Js.num(fuel) + " l"),
            ),
            sections = listOfNotNull(
                chartSection("Area worked by machine", rows.map { Point(it["machine"]?.toString() ?: "-", numberOf(it["area"])) }, unit = "ha"),
                chartSection("Diesel by machine", rows.map { Point(it["machine"]?.toString() ?: "-", numberOf(it["fuel"])) }, unit = "l"),
                Section(
                    "Findings",
                    notes = buildList {
                        val busiest = rows.maxByOrNull { numberOf(it["hours"]) }?.takeIf { numberOf(it["hours"]) > 0 }
                        if (busiest != null) add("${busiest["machine"]} worked the most: ${Js.num(numberOf(busiest["hours"]))} h on ${Js.num(numberOf(busiest["area"]))} ha.")
                        val idle = rows.filter { numberOf(it["operations"]) == 0.0 }.map { it["machine"] }
                        if (idle.isNotEmpty()) add("Not used this year: ${idle.joinToString(", ")}.")
                        val area = rows.total("area")
                        if (area > 0 && fuel > 0) add("Diesel use across the fleet: ${Js.num(Js.round(fuel / area, 1))} l/ha.")
                    },
                ).takeIf { !it.notes.isNullOrEmpty() },
            ),
        )
    }

    private class CropGroup {
        var parcels = 0
        var area = 0.0
        var yieldT = 0.0
        var harvestedArea = 0.0
    }

    @JvmStatic
    fun cropsReport(year: Int, parcels: List<ReportParcel>, seasons: List<ReportSeason>): ReportTable {
        val groups = LinkedHashMap<CropCode, CropGroup>()
        for (season in seasons) {
            val parcel = parcels.firstOrNull { it.id == season.parcelId } ?: continue
            val group = groups.getOrPut(season.crop) { CropGroup() }
            group.parcels += 1
            group.area += parcel.areaHa
            val yieldT = season.yieldT
            if (yieldT != null) {
                group.yieldT += yieldT
                group.harvestedArea += parcel.areaHa
            }
        }
        val total = groups.values.sumOfDoubles { it.area }
        val rows = groups
            .map { (crop, group) ->
                row(
                    "crop" to Crops.name(crop),
                    "parcels" to group.parcels,
                    "area" to round(group.area),
                    "share" to if (total > 0) Js.round(group.area / total * 100, 1) else 0.0,
                    "yield" to if (group.yieldT != 0.0) Js.round(group.yieldT, 1) else null,
                    "perHa" to if (group.harvestedArea != 0.0) round(group.yieldT / group.harvestedArea) else null,
                )
            }
            .sortedByDescending { numberOf(it["area"]) }
            .toMutableList()
        val harvested = rows.total("yield")
        return ReportTable(
            "Crops", "Year $year",
            listOf(
                Column.text("crop", "Crop", 1.3), Column.number("parcels", "Parcels", 0.7), Column.number("area", "Area (ha)", 0.9),
                Column.number("share", "Share (%)", 0.8), Column.number("yield", "Yield (t)", 0.9), Column.number("perHa", "t/ha", 0.7),
            ),
            rows,
            row("parcels" to rows.total("parcels"), "area" to round(total), "yield" to Js.round(harvested, 1)),
            "portrait",
            Chart("Area by crop", "crop", "area", null, null, "ha"),
            listOf(
                SummaryItem("Crops", rows.size.toString()),
                SummaryItem("Cultivated area", Js.num(Js.round(total, 1)) + " ha"),
                SummaryItem("Harvested", Js.num(Js.round(harvested, 0)) + " t"),
            ),
            sections = listOfNotNull(
                chartSection("Share of the area by crop", rows.map { Point(it["crop"]?.toString() ?: "-", numberOf(it["share"])) }, unit = "%"),
                chartSection("Yield per hectare by crop", rows.map { Point(it["crop"]?.toString() ?: "-", numberOf(it["perHa"])) }, unit = "t/ha"),
            ),
        )
    }

    @JvmStatic
    fun profitabilityReport(year: Int, parcels: List<FarmParcelEconomics>, summary: FarmEconomics): ReportTable {
        val rows = parcels
            .filter { it.result.season.total > 0 }
            .map { item ->
                val result = item.result
                val outlook = result.actual ?: result.expected
                row(
                    "parcel" to item.name,
                    "crop" to (item.cropName ?: ""),
                    "area" to round(result.areaHa),
                    "costPerHa" to result.season.perHa,
                    "revenuePerHa" to outlook?.revenuePerHa,
                    "profitPerHa" to outlook?.profitPerHa,
                    "margin" to outlook?.marginPct,
                    "profit" to outlook?.profit,
                    "basis" to when {
                        result.actual != null -> "Actual"
                        result.expected != null -> "Expected"
                        else -> ""
                    },
                )
            }
        return ReportTable(
            "Profitability", "Year $year, in euro",
            listOf(
                Column.text("parcel", "Parcel", 1.3), Column.text("crop", "Crop", 0.9), Column.number("area", "ha", 0.6),
                Column.money("costPerHa", "Cost/ha", 0.9), Column.money("revenuePerHa", "Revenue/ha", 0.9),
                Column.money("profitPerHa", "Profit/ha", 0.9), Column.number("margin", "Margin %", 0.7),
                Column.money("profit", "Profit", 1.0), Column.text("basis", "Basis", 0.7),
            ),
            rows,
            row("area" to round(rows.total("area")), "profit" to round(rows.total("profit"))),
            "landscape",
            Chart("Profit by parcel", "parcel", "profit", null, true, null),
            listOf(
                SummaryItem("Average cost", Money.formatEuro(summary.costPerHa, 0) + "/ha"),
                SummaryItem("Average profit", summary.profitPerHa?.let { Money.formatEuro(it, 0) + "/ha" } ?: "-"),
                SummaryItem("Best field", summary.mostProfitableParcel?.label ?: "-"),
                SummaryItem("Best crop", summary.mostProfitableCrop?.label ?: "-"),
            ),
            sections = listOfNotNull(
                chartSection("Profit per hectare by crop", groupPoints(summary.byCrop, ::profitPerHa), money = true),
                chartSection("Cost per hectare by parcel", groupPoints(summary.byParcel) { it.costPerHa }, money = true),
                groupTableSection("By crop", "Crop", summary.byCrop),
                groupTableSection("By tillage technology", "Technology", summary.byTillage),
                Section("Findings", notes = economicFindings(summary)),
            ),
        )
    }

    @JvmStatic
    fun farmReport(
        year: Int,
        farmName: String?,
        parcels: List<ReportParcel>,
        runs: List<ReportRun>,
        tasks: List<FieldTask>,
        economics: FarmEconomics?,
        now: Instant,
    ): ReportTable {
        val yearPrefix = year.toString()
        val yearRuns = runs.filter { it.startedAt.startsWith(yearPrefix) && it.status != "CANCELLED" }
        val area = parcels.sumOfDoubles { it.areaHa }
        val cultivated = parcels.filter { it.crop != null }.sumOfDoubles { it.areaHa }
        val statuses = parcels.map { statusOf(it, tasks, runs, now) }
        val scored = statuses.filter { it.completionScore != null }
        val byType = LinkedHashMap<String?, Double>()
        for (run in yearRuns) {
            byType.merge(run.type, workedArea(run)) { a, b -> a + b }
        }
        val completion = if (scored.isEmpty()) {
            "-"
        } else {
            "${Math.round(scored.sumOfDoubles { it.completionScore!!.toDouble() } / scored.size)}%"
        }

        val rows = mutableListOf<Map<String, Any?>>()
        fun metric(label: String?, value: String) {
            rows += row("metric" to label, "value" to value)
        }
        metric("Parcels", parcels.size.toString())
        metric("Total area", Js.num(Js.round(area, 1)) + " ha")
        metric("Cultivated area", Js.num(Js.round(cultivated, 1)) + " ha")
        metric("Operations carried out", yearRuns.size.toString())
        metric("Area worked", Js.num(Js.round(yearRuns.sumOfDoubles(::workedArea), 1)) + " ha")
        metric("Diesel used", "${Math.round(yearRuns.sumOfDoubles { it.fuelL ?: 0.0 })} l")
        metric("Parcels fully completed", statuses.count { it.state == FieldState.COMPLETE }.toString())
        metric("Parcels with overdue work", statuses.count { it.state == FieldState.OVERDUE }.toString())
        metric("Average field completion", completion)
        for ((type, worked) in byType) {
            metric(Economics.WORK_OPERATION_LABELS[type] ?: type, Js.num(Js.round(worked, 1)) + " ha")
        }
        val categoryRows = mutableListOf<EconomicCategory>()
        if (economics != null) {
            metric("Production cost", Money.formatEuro(economics.cost, 0))
            metric("Cost per hectare", Money.formatEuro(economics.costPerHa, 2))
            metric("Profit", Money.formatEuro(economics.actualProfit ?: economics.expectedProfit, 0))
            for (category in EconomicCategory.entries) {
                val amount = economics.byCategory.getValue(category)
                if (amount > 0) {
                    categoryRows += category
                    metric("Cost: " + Economics.LABELS[category], Money.formatEuro(amount, 0))
                }
            }
        }
        val chart = if (economics != null && categoryRows.isNotEmpty()) {
            Chart(
                "Production cost by category", null, null,
                categoryRows.map { Point(Economics.LABELS.getValue(it), economics.byCategory.getValue(it)) },
                true, null,
            )
        } else {
            null
        }
        val summary = mutableListOf(
            SummaryItem("Area", Js.num(Js.round(area, 1)) + " ha"),
            SummaryItem("Operations", yearRuns.size.toString()),
        )
        if (economics != null) {
            summary += SummaryItem("Cost per hectare", Money.formatEuro(economics.costPerHa, 0))
        }
        summary += SummaryItem("Field completion", completion)

        // Every parcel with its crop, field status, cost and profit, as the dashboard lists them.
        val economicsByParcel = economics?.byParcel.orEmpty().associateBy { it.key }
        val parcelRows = parcels.mapIndexed { i, parcel ->
            val status = statuses[i]
            val group = economicsByParcel[parcel.id]
            row(
                "parcel" to parcel.name,
                "crop" to (parcel.crop?.let(Crops::name) ?: ""),
                "area" to round(parcel.areaHa),
                "tillage" to (parcel.tillage?.let { Tillage.profile(it).badge } ?: ""),
                "status" to FieldStatusRules.LABELS[status.state],
                "completion" to status.completionScore,
                "costPerHa" to group?.costPerHa?.takeIf { it > 0 }?.let(::round),
                "profitPerHa" to group?.let(::profitPerHa)?.let(::round),
            )
        }
        val farmNotes = mutableListOf<String>()
        val free = area - cultivated
        if (free > 0.05) farmNotes += "${Js.num(Js.round(free, 1))} ha have no crop recorded for $year."
        val overdue = parcels.filterIndexed { i, _ -> statuses[i].state == FieldState.OVERDUE }.map { it.name }
        if (overdue.isNotEmpty()) farmNotes += "Overdue work on: ${overdue.joinToString(", ")}."
        val running = runs.count(::isActive)
        if (running > 0) farmNotes += "$running field operation${if (running == 1) " is" else "s are"} in progress."
        if (economics != null) farmNotes += economicFindings(economics)

        val sections = listOfNotNull(
            economics?.let { chartSection("Cost per hectare by crop", groupPoints(it.byCrop) { group -> group.costPerHa }, money = true) },
            economics?.let { chartSection("Profit per hectare by parcel", groupPoints(it.byParcel, ::profitPerHa), money = true) },
            chartSection(
                "Area worked by operation",
                byType.map { (type, worked) -> Point(Economics.WORK_OPERATION_LABELS[type] ?: type ?: "-", Js.round(worked, 1)) },
                unit = "ha",
            ),
            Section(
                "Parcels",
                columns = listOf(
                    Column.text("parcel", "Parcel", 1.3), Column.text("crop", "Crop", 0.9), Column.number("area", "ha", 0.6),
                    Column.text("tillage", "Tillage", 0.7), Column.text("status", "Status", 1.0),
                    Column.number("completion", "Done %", 0.6), Column.money("costPerHa", "Cost/ha", 0.8),
                    Column.money("profitPerHa", "Profit/ha", 0.8),
                ),
                rows = parcelRows,
            ).takeIf { parcelRows.isNotEmpty() },
            Section("Findings", notes = farmNotes).takeIf { farmNotes.isNotEmpty() },
        )
        return ReportTable(
            "Farm overview, $farmName", "Year $year",
            listOf(Column.text("metric", "Indicator", 2.0), Column.number("value", "Value", 1.2)),
            rows, null, "portrait", chart, summary, sections,
        )
    }

    /** The chart points of a report, largest first, capped for legibility. */
    @JvmStatic
    fun reportChartPoints(report: ReportTable, max: Int): List<Point> = chartPoints(report.chart, report.rows, max)

    /** The points of [chart], from its own points or from the [rows] it reads, largest first. */
    @JvmStatic
    fun chartPoints(chart: Chart?, rows: List<Map<String, Any?>>, max: Int): List<Point> {
        if (chart == null) return listOf()
        val labelKey = chart.labelKey
        val valueKey = chart.valueKey
        val points = when {
            chart.points != null -> chart.points
            labelKey != null && valueKey != null -> rows.map { Point(it[labelKey]?.toString() ?: "", toNumber(it[valueKey])) }
            else -> listOf()
        }
        return points
            .filter { it.value.isFinite() && it.value != 0.0 }
            .sortedByDescending { abs(it.value) }
            .take(max)
    }

    /** `Number(value)`: null is 0, text is parsed, anything else is NaN. */
    private fun toNumber(value: Any?): Double {
        if (value == null) {
            return 0.0
        }
        if (value is Number) {
            return value.toDouble()
        }
        // String.trim() semantics: strip control characters and spaces, not every Unicode space.
        val text = value.toString().trim { it <= ' ' }
        if (text.isEmpty()) {
            return 0.0
        }
        return try {
            java.lang.Double.parseDouble(text)
        } catch (e: NumberFormatException) {
            Double.NaN
        }
    }
}
