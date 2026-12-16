<script setup lang="ts">
import { ChevronLeft, Ellipsis } from '@lucide/vue'
import { useElementBounding, useWindowSize } from '@vueuse/core'
import { computed, ref, useTemplateRef, watch } from 'vue'
import { Button } from '@/components/ui/button'
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import type { PluginHost } from '@/plugins/api'
import PriceChart, { type Level, type Trade } from '../charts/PriceChart.vue'
import SignedBars from '../charts/SignedBars.vue'
import { axis } from '../charts/geometry'
import { amount, breakEvenPrice, date, dateTime, inUnit, month, percent, price } from '../format'
import { errorText, t } from '../labels'
import { PERIODS, valueOf, type Trading } from '../model'
import CalculationIssues from '../parts/CalculationIssues.vue'
import CoreEditor from '../parts/CoreEditor.vue'
import CountSettings from '../parts/CountSettings.vue'
import Line from '../parts/Line.vue'
import ReadStatus from '../parts/ReadStatus.vue'

/**
 * One coin's position on its own page: what is held and its entry, the cycle's break-even and result, the
 * core the owner marked, and the lots, in the unit and by the method chosen for the list.
 */
const props = defineProps<{ host: PluginHost; trading: Trading }>()
const model = props.trading.coin
const pnl = props.trading.pnl
const zone = Intl.DateTimeFormat().resolvedOptions().timeZone
const STABLES = new Set(['USDT', 'USDC', 'FDUSD', 'USDE', 'DAI', 'TUSD'])
const summary = computed(() => {
  const value = valueOf(model.summary.value)
  return value && value.coin === model.coin.value ? value : null
})
const headline = computed(() =>
  summary.value?.closed ? summary.value.result : summary.value?.cycle_pnl,
)
const incomplete = computed(() => {
  const value = summary.value
  return (
    !!value &&
    [
      value.result,
      value.realized,
      value.realized_in_range,
      value.unrealized,
      value.income,
      value.income_in_range,
      value.fees,
      value.value,
      headline.value,
    ].some((value) => value == null)
  )
})
const unit = computed(() => summary.value?.unit ?? pnl.shownUnit())
/** USD, the strategy coin, what the coin was traded against and the coin itself. */
const units = computed(() => {
  const list = valueOf(pnl.positions.value)
  return [
    ...new Set(
      [
        'USD',
        list?.strategy_coin,
        unit.value,
        summary.value?.traded_against,
        model.coin.value,
      ].filter((coin): coin is string => !!coin && !STABLES.has(coin)),
    ),
  ]
})
const negative = (value: string | null | undefined) => !!value && value.startsWith('-')
const nonZero = (value: string | null | undefined) => !!value && /[1-9]/.test(value)
const tone = (value: string | null | undefined) =>
  !nonZero(value) ? '' : negative(value) ? 'text-destructive' : 'text-success'
const money = (value: string | null | undefined, sign = false) =>
  value == null ? t('calculation_unknown') : inUnit(value, unit.value, sign)
/** A price of the coin in the unit, cents and below shown too. */
const cost = (value: string | null | undefined) =>
  value == null ? t('calculation_unknown') : price(value, unit.value)
const quantity = (value: string | null) =>
  value === null ? t('calculation_unknown') : amount(value)
const result = (value: string | null | undefined, pct?: string | null) =>
  value == null
    ? t('calculation_unknown')
    : `${money(value, true)}${pct ? ` (${percent(pct)})` : ''}`
const against = computed(() => {
  const coin = summary.value?.traded_against
  return coin && !STABLES.has(coin) && coin !== unit.value ? coin : null
})
const core = computed(() => summary.value?.core ?? null)
const uncertainCore = computed(() => core.value?.qty === null || core.value?.sold_qty === null)
/** The core has fewer coins than marked: fewer were held on its day, or some left the exchange since. */
const partial = computed(
  () => core.value?.qty != null && Number(core.value.qty) < Number(core.value.asked),
)
const panels = [
  'position_chart',
  'position_results',
  'position_calculation',
  'position_core',
] as const
const panel = ref<(typeof panels)[number]>('position_chart')
const { height } = useWindowSize()
const chartPanel = useTemplateRef<HTMLElement>('chartPanel')
// Changing the plot height inside its own resize notification triggers a WebKit observer loop.
const { top: chartTop } = useElementBounding(chartPanel, {
  updateTiming: 'next-frame',
  windowScroll: false,
})
// Keep the plot stable on scroll. Leave room for the dates, legend, panel padding and app navigation.
const chartHeight = computed(() => {
  const bottom =
    parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--app-bottom')) || 0
  const available = height.value - (chartTop.value + window.scrollY) - bottom - 100
  return Math.max(132, Math.min(480, Math.floor(available)))
})
const editingCore = ref(false)
watch(
  () => model.coin.value,
  () => {
    editingCore.value = false
    panel.value = 'position_chart'
  },
)
const saveCore = async (qty: string | null, since: string | null = null) => {
  if (summary.value && (await pnl.setCore(summary.value.coin, qty, since)))
    editingCore.value = false
}
const chart = computed(() => {
  const value = valueOf(model.chart.value)
  return value && value.coin === model.coin.value && value.unit === unit.value ? value : null
})
/** A price of the chart in the unit, rounded as prices in it are shown. */
const shown = (value: number) => cost(value.toFixed(unit.value === 'USD' ? 12 : 8))
const series = computed(() => {
  const value = chart.value
  if (!value) return null
  const coin = value.coin
  const points = value.points
    .map((point) => ({ x: Date.parse(point.time), y: Number(point.price) }))
    .filter((point) => Number.isFinite(point.x) && Number.isFinite(point.y))
  const trades: Trade[] = value.trades.map((trade) => ({
    x: Date.parse(trade.time),
    y: Number(trade.price),
    side: trade.side === 'sell' ? 'sell' : 'buy',
    text: t(
      trade.side === 'sell' ? 'chart_sold' : 'chart_bought',
      `${amount(trade.qty)} ${coin}`,
      cost(trade.price),
    ),
  }))
  const levels: Level[] = []
  const add = (key: string, raw: string | null | undefined, label: string, tone: Level['tone']) => {
    if (raw && !negative(raw)) levels.push({ key, value: Number(raw), label, tone })
  }
  add('even', value.lines.break_even, t('level_even'), 'even')
  add('core', value.lines.core_entry, t('level_core'), 'core')
  return { points, trades, levels }
})
const months = computed(() =>
  (summary.value?.realized_by_month ?? []).map((item) => ({
    key: item.month,
    tick: month(item.month),
    label: month(item.month, true),
    parts: [
      {
        value: item.realized === null ? null : Number(item.realized),
        text: result(item.realized),
      },
    ],
  })),
)
const refresh = () => void model.refresh()
const origin = computed(() => {
  const from = props.host.route?.value.ids.from
  return from === 'home' || from === 'trades' || from === 'cashflow' ? from : 'pnl'
})
const back = () => props.host.navigate({ name: origin.value, ids: {} })
const links = ['trades', 'orders', 'cashflow'] as const
function openActivity(name: (typeof links)[number]) {
  if (summary.value) props.host.navigate({ name, ids: { coin: summary.value.coin } })
}
</script>

<template>
  <div class="space-y-2">
    <div class="flex flex-wrap items-center justify-between gap-x-1">
      <Button
        variant="ghost"
        size="sm"
        class="-ms-2"
        :aria-label="t(origin === 'home' ? 'tab_portfolio' : `tab_${origin}`)"
        @click="back"
      >
        <ChevronLeft class="size-4" /><span class="hidden md:inline">{{
          t(origin === 'home' ? 'tab_portfolio' : `tab_${origin}`)
        }}</span>
      </Button>
      <CountSettings :model="pnl" :units="units" />
      <DropdownMenu v-if="summary">
        <DropdownMenuTrigger as-child>
          <Button variant="ghost" size="icon" :aria-label="t('coin_actions', summary.coin)">
            <Ellipsis class="size-5" />
          </Button>
        </DropdownMenuTrigger>
        <DropdownMenuContent align="end">
          <DropdownMenuItem v-for="link in links" :key="link" @select="openActivity(link)">
            {{ link === 'orders' ? t('open_orders') : t(`tab_${link}`) }}
          </DropdownMenuItem>
        </DropdownMenuContent>
      </DropdownMenu>
    </div>
    <p v-if="pnl.saveError.value && !editingCore" class="text-destructive text-sm" role="alert">
      {{ errorText(pnl.saveError.value) }}
    </p>
    <ReadStatus :model="model.summary.value" :host="host" @retry="refresh" />
    <CalculationIssues v-if="summary" :issues="summary.issues" :missing="incomplete" />
    <div v-if="summary" data-testid="pnl" class="min-w-0 space-y-2 [overflow-wrap:anywhere]">
      <header
        class="bg-card grid grid-cols-2 items-center gap-x-3 gap-y-3 rounded-2xl border p-3 tabular-nums md:grid-cols-[1.2fr_1fr_1fr_1.4fr] md:p-4"
      >
        <div>
          <h2 class="flex flex-wrap items-baseline gap-x-1 text-xl font-semibold tracking-tight">
            {{ summary.coin }}
            <span class="text-muted-foreground text-sm font-normal">/ {{ unit }}</span>
          </h2>
          <p class="text-xs">
            <span class="sr-only">{{ t('position_volume') }} </span>{{ amount(summary.open_qty) }}
            {{ summary.coin }}
          </p>
          <p class="text-muted-foreground text-xs">
            <span class="sr-only">{{ t('position_value') }} </span>{{ money(summary.value) }}
          </p>
        </div>
        <div class="text-right md:order-last">
          <p class="text-muted-foreground text-xs">
            {{ summary.closed ? t('coin_result') : t('cycle_pnl') }}
          </p>
          <p :class="['text-xl font-semibold tracking-tight lg:text-2xl', tone(headline)]">
            {{ result(headline) }}
          </p>
          <span v-if="summary.closed" class="text-muted-foreground text-xs">{{
            t('position_closed')
          }}</span>
          <span
            v-else-if="summary.cycle_pnl_pct != null"
            :class="[
              'inline-block rounded-md px-1.5 py-0.5 text-xs font-semibold',
              tone(summary.cycle_pnl),
              !nonZero(summary.cycle_pnl)
                ? 'bg-muted'
                : negative(summary.cycle_pnl)
                  ? 'bg-destructive/10'
                  : 'bg-success-surface',
            ]"
          >
            {{ percent(summary.cycle_pnl_pct) }}
          </span>
        </div>
        <div class="border-t pt-2 md:border-t-0 md:border-l md:pt-0 md:pl-4">
          <p class="text-muted-foreground text-xs">{{ t('mark_price') }}</p>
          <p class="font-semibold lg:text-xl">{{ cost(summary.mark) }}</p>
        </div>
        <div
          class="border-t pt-2 text-right md:border-t-0 md:border-l md:pt-0 md:pl-4 md:text-left"
        >
          <p class="text-muted-foreground text-xs">{{ t('break_even') }}</p>
          <p class="font-semibold lg:text-xl" data-testid="break-even">
            {{ breakEvenPrice(summary.break_even, unit) }}
          </p>
        </div>
      </header>
      <div class="text-muted-foreground space-y-1 text-xs empty:hidden">
        <p v-if="summary.opening && nonZero(summary.opening.qty) && !negative(summary.opening.qty)">
          {{
            t(
              'opening_note',
              dateTime(summary.opening.at, zone),
              `${amount(summary.opening.qty)} ${summary.coin}`,
            )
          }}
        </p>
        <p v-if="summary.opening && negative(summary.opening.qty)" class="text-warning">
          {{ t('opening_negative', dateTime(summary.opening.at, zone)) }}
        </p>
        <p v-if="nonZero(summary.unexplained_qty)" class="text-warning">
          {{ t('unexplained_note', `${amount(summary.unexplained_qty)} ${summary.coin}`) }}
        </p>
        <p v-if="nonZero(summary.short_qty)" class="text-warning">
          {{ t('short_note', `${amount(summary.short_qty)} ${summary.coin}`) }}
        </p>
        <p v-if="summary.unpriced_events" class="text-warning">
          {{ t('unpriced_note', String(summary.unpriced_events)) }}
        </p>
      </div>

      <p v-if="uncertainCore" class="text-warning text-sm">{{ t('core_allocation_unknown') }}</p>
      <div class="bg-card min-w-0 rounded-2xl border">
        <div class="flex flex-wrap items-center justify-between gap-x-4 border-b px-2 md:px-4">
          <div class="grid w-full grid-cols-4 gap-1 sm:flex sm:w-auto sm:gap-4">
            <button
              v-for="item in panels"
              :key="item"
              type="button"
              :aria-pressed="panel === item"
              :class="[
                'min-h-11 border-b-2 px-1 text-xs font-medium sm:text-sm',
                panel === item
                  ? 'border-primary text-foreground'
                  : 'text-muted-foreground hover:text-foreground border-transparent',
              ]"
              @click="panel = item"
            >
              {{ t(item) }}
            </button>
          </div>
          <div
            v-if="panel === 'position_chart' || panel === 'position_results'"
            class="flex w-full flex-wrap items-center justify-between gap-1 md:w-auto"
            role="group"
            :aria-label="t('period')"
          >
            <button
              v-for="period in PERIODS"
              :key="period.key"
              type="button"
              :aria-label="t(period.label)"
              :aria-pressed="pnl.period.value === period"
              class="min-h-10 min-w-10 text-xs font-medium pointer-coarse:min-h-11"
              @click="trading.selectPeriod(period)"
            >
              <span
                :class="[
                  'block rounded-lg px-1.5 py-1',
                  pnl.period.value === period
                    ? 'bg-accent text-accent-foreground'
                    : 'text-muted-foreground hover:text-foreground',
                ]"
                >{{ t(`range_${period.key}`) }}</span
              >
            </button>
          </div>
        </div>
        <section
          ref="chartPanel"
          :hidden="panel !== 'position_chart'"
          class="min-w-0 space-y-1 p-3"
          data-testid="price-chart"
        >
          <p v-if="unit === summary.coin" class="text-muted-foreground text-sm">
            {{ t('chart_same_unit', summary.coin) }}
          </p>
          <template v-else>
            <ReadStatus :model="model.chart.value" :host="host" shape="chart" @retry="refresh" />
            <CalculationIssues v-if="chart" :issues="chart.issues" />
            <p v-if="series && series.points.length < 2" class="text-muted-foreground text-sm">
              {{ t('chart_empty') }}
            </p>
            <PriceChart
              v-else-if="series"
              :height="chartHeight"
              :points="series.points"
              :trades="series.trades"
              :levels="series.levels"
              :label="t('price_chart')"
              :format-x="(x) => dateTime(new Date(x).toISOString(), zone)"
              :format-y="shown"
              :format-tick="(y, step) => axis(y, step)"
            />
            <p
              v-if="series && series.points.length >= 2"
              class="text-muted-foreground flex flex-wrap justify-center gap-x-3 gap-y-1 text-xs"
            >
              <span><span class="text-success">▲</span> {{ t('legend_buy') }}</span>
              <span><span class="text-destructive">▼</span> {{ t('legend_sell') }}</span>
              <span v-for="level in series?.levels ?? []" :key="level.key">
                <span
                  aria-hidden="true"
                  class="inline-block w-4 border-t-2 border-dashed align-middle"
                  :class="level.tone === 'even' ? 'border-chart-2' : 'border-chart-4'"
                ></span>
                {{ level.label }}<span v-if="level.key !== 'even'"> {{ shown(level.value) }}</span>
              </span>
            </p>
          </template>
        </section>
        <section :hidden="panel !== 'position_results'" class="min-w-0 p-4">
          <div class="grid gap-4 lg:grid-cols-2">
            <div class="space-y-2">
              <h3 class="text-muted-foreground text-sm">{{ t('coin_result') }}</h3>
              <p :class="['text-2xl font-semibold tabular-nums', tone(summary.result)]">
                {{ result(summary.result) }}
              </p>
              <dl class="divide-y">
                <Line :label="t('realized')" :value="result(summary.realized)" />
                <Line
                  :label="t('unrealized')"
                  :value="result(summary.unrealized, summary.unrealized_pct)"
                />
                <Line :label="t('income')" :value="result(summary.income)" />
              </dl>
              <p class="text-muted-foreground text-xs">{{ t('result_hint') }}</p>
              <h3 class="pt-2 text-sm font-medium">{{ t(pnl.period.value.label) }}</h3>
              <dl class="divide-y">
                <Line :label="t('realized_range')" :value="result(summary.realized_in_range)" />
                <Line :label="t('income_range')" :value="result(summary.income_in_range)" />
              </dl>
            </div>
            <section v-if="months.length" class="min-w-0 space-y-2" data-testid="coin-months">
              <h3 class="font-semibold">{{ t('realized_by_month') }}</h3>
              <p class="text-muted-foreground text-sm">
                {{ t(pnl.period.value.label) }}
              </p>
              <SignedBars
                :columns="months"
                :label="t('realized_by_month')"
                :idle="t('pnl_months_hint')"
                :format-tick="(y, step) => axis(y, step)"
              />
            </section>
          </div>
        </section>
        <section :hidden="panel !== 'position_calculation'" class="space-y-2 p-4">
          <h3 class="font-semibold">{{ t('calc_details') }}</h3>
          <p class="text-muted-foreground text-sm">{{ t('cycle_pnl_hint') }}</p>
          <p
            v-if="summary.cycle_started_at && summary.break_even"
            class="text-muted-foreground text-sm"
          >
            {{ t('break_even_since', dateTime(summary.cycle_started_at, zone)) }}
          </p>
          <p v-if="against" class="text-muted-foreground text-sm">
            {{ t('traded_against', against) }} ·
            <button
              type="button"
              class="text-primary underline-offset-4 hover:underline"
              @click="pnl.count(against)"
            >
              {{ t('show_in', against) }}
            </button>
          </p>
          <p class="text-muted-foreground text-sm">{{ t('avg_entry_hint') }}</p>
          <dl class="divide-y">
            <Line
              :label="t('avg_entry') + ' · ' + summary.lot_method.toUpperCase()"
              :value="cost(summary.avg_entry)"
            />
            <Line
              v-if="summary.held_qty != null"
              :label="t('held')"
              :value="amount(summary.held_qty) + ' ' + summary.coin"
            />
            <Line :label="t('open_cost')" :value="money(summary.open_cost)" />
            <Line :label="t('fees')" :value="money(summary.fees)" />
            <Line :label="t('avg_buy')" :value="cost(summary.avg_buy)" />
            <Line
              v-if="summary.realized_in_cycle != null"
              :label="t('realized_cycle')"
              :value="result(summary.realized_in_cycle)"
            />
          </dl>
          <details v-if="summary.recent_results.length" class="rounded-xl border px-5">
            <summary class="cursor-pointer py-3 text-sm font-medium">
              {{ t('recent_results', t(pnl.period.value.label)) }}
            </summary>
            <dl class="divide-y pb-2">
              <Line
                v-for="(entry, index) in summary.recent_results"
                :key="index"
                :label="
                  dateTime(entry.time, zone) +
                  ' · ' +
                  t(entry.kind === 'income' ? 'income' : 'realized_event')
                "
                :value="result(entry.amount)"
              />
            </dl>
          </details>
          <details
            v-if="summary.lots.length && !uncertainCore"
            class="rounded-xl border"
            data-testid="position-lots"
          >
            <summary class="cursor-pointer px-5 py-3 text-sm font-medium">
              {{ t('lots_title', String(summary.lots.length), String(summary.lots_total)) }}
            </summary>
            <ul class="text-muted-foreground space-y-1 border-t px-5 py-3 text-sm tabular-nums">
              <li v-for="(lot, index) in summary.lots" :key="index">
                {{
                  t(
                    lot.core ? 'core_lot' : 'lot_line',
                    `${amount(lot.qty)} ${summary.coin}`,
                    cost(lot.unit_cost),
                  )
                }}
              </li>
            </ul>
          </details>
        </section>
        <section :hidden="panel !== 'position_core'" class="space-y-2 p-4" data-testid="core">
          <h3 class="font-semibold">{{ t('core_title') }}</h3>
          <template v-if="core">
            <dl class="divide-y">
              <Line
                :label="t('core_held')"
                :value="
                  t('core_line', `${quantity(core.qty)} ${summary.coin}`, date(core.since, zone))
                "
              />
              <Line :label="t('core_entry')" :value="cost(core.entry)" />
              <Line :label="t('core_unrealized')" :value="result(core.unrealized)" />
              <Line
                v-if="core.sold_qty === null || nonZero(core.sold_qty)"
                :label="
                  core.sold_qty === null
                    ? t('core_sold_unknown')
                    : t(
                        'core_sold',
                        `${quantity(core.sold_qty)} ${summary.coin}`,
                        cost(core.sold_price),
                      )
                "
                :value="result(core.sold_unrealized)"
              />
            </dl>
            <p v-if="partial" class="text-warning text-xs">
              {{ t('core_partial', `${amount(core.qty)} ${summary.coin}`) }}
            </p>
          </template>
          <p v-else class="text-muted-foreground text-sm">{{ t('core_none') }}</p>

          <CoreEditor
            v-if="editingCore"
            :coin="summary.coin"
            :held="summary.open_qty"
            :method="pnl.shownMethod()"
            :core="core"
            :busy="pnl.saving.value"
            :error="pnl.saveError.value"
            @save="(qty, since) => saveCore(qty, since)"
            @cancel="editingCore = false"
          />
          <div v-else-if="pnl.canSetCore.value" class="flex flex-wrap gap-2">
            <Button variant="outline" size="sm" @click="editingCore = true">
              {{ core ? t('core_edit') : t('core_mark') }}
            </Button>
            <Button
              v-if="core"
              variant="ghost"
              size="sm"
              :disabled="pnl.saving.value"
              @click="saveCore(null)"
            >
              {{ t('core_remove') }}
            </Button>
          </div>
        </section>
      </div>
    </div>
  </div>
</template>
