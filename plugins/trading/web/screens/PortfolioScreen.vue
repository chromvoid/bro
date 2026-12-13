<script setup lang="ts">
import { ChevronRight } from '@lucide/vue'
import { computed } from 'vue'
import DataNotes from '@/components/DataNotes.vue'
import type { PluginHost } from '@/plugins/api'
import AreaChart from '../charts/AreaChart.vue'
import ShareBar from '../charts/ShareBar.vue'
import { axis } from '../charts/geometry'
import { ACCOUNTS, type Balance } from '../contracts'
import { amount, dateTime, percent, price, usd } from '../format'
import { earnLabel, placeLabel, t } from '../labels'
import { PERIODS, samples, valueOf, type Trading } from '../model'
import Chips from '../parts/Chips.vue'
import Line from '../parts/Line.vue'
import Figure from '../parts/Figure.vue'
import ReadStatus from '../parts/ReadStatus.vue'

const props = defineProps<{ host: PluginHost; trading: Trading }>()
const model = props.trading.portfolio
const zone = Intl.DateTimeFormat().resolvedOptions().timeZone
const overview = computed(() => valueOf(model.overview.value))
const history = computed(() => valueOf(model.history.value))
const change = computed(() => history.value?.change)
const interval = computed(() => {
  const rows = history.value?.points
  return rows && rows.length > 1
    ? t('comparison', dateTime(rows[0]!.time, zone), dateTime(rows.at(-1)!.time, zone))
    : ''
})
const unpriced = computed(
  () =>
    overview.value?.unpriced_count ??
    overview.value?.balances.filter((item) => item.usd_value == null).length ??
    0,
)
const points = computed(() => (history.value ? samples(history.value) : []))
/** Money moved between points, when it is more than noise next to the value. */
const marks = computed(() =>
  points.value.flatMap((point, index) => {
    if (!index || point.flow === null) return []
    if (Math.abs(point.flow) < Math.max(10, point.y * 0.005)) return []
    const text = t('balance_net') + ' ' + usd(point.flow.toFixed(2), true)
    return [{ index, tone: point.flow > 0 ? ('up' as const) : ('down' as const), text }]
  }),
)
const sign = (value: string | null | undefined) =>
  !value || !/[1-9]/.test(value) ? '' : value.startsWith('-') ? 'text-destructive' : 'text-success'
/** «Единый 100 · Funding 150» when a coin is not only on the Unified account. */
const spread = (balance: Balance) => {
  const held = ACCOUNTS.filter((account) => balance.accounts?.[account])
  if (held.length < 2 && (held[0] ?? 'unified') === 'unified') return null
  return held
    .map((account) => `${placeLabel(account)} ${amount(balance.accounts?.[account])}`)
    .join(' · ')
}
const shares = computed(() => {
  const balances = overview.value?.balances ?? []
  if (unpriced.value || balances.some((balance) => balance.usd_value == null)) return null
  return balances.map((balance) => ({
    key: balance.coin,
    label: balance.coin,
    value: Number(balance.usd_value),
  }))
})
const refresh = () => void model.refresh()
const openCoin = (coin: string) =>
  props.host.navigate({ name: 'position', ids: { coin, from: 'home' } })
</script>

<template>
  <div class="grid min-w-0 grid-cols-1 gap-4 md:grid-cols-2">
    <ReadStatus :model="model.overview.value" :host="host" class="md:col-span-2" @retry="refresh" />
    <section
      v-if="overview"
      class="bg-card space-y-4 rounded-3xl border p-5 md:col-span-2"
      data-testid="portfolio"
    >
      <div class="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 class="text-muted-foreground text-sm">{{ t('total') }}</h2>
          <p class="text-4xl font-semibold tracking-tight tabular-nums">
            <Figure :text="overview.total_usd == null ? null : usd(overview.total_usd)" />
          </p>
          <p v-if="unpriced" class="text-warning mt-1 text-sm" role="status">
            {{ t('balance_partial', String(unpriced)) }}
          </p>
          <p v-if="overview.freshness.missing_quotes" class="text-warning mt-1 text-sm">
            {{ t('fallback_quotes', String(overview.freshness.missing_quotes)) }}
          </p>
        </div>
        <details class="text-muted-foreground text-sm">
          <summary class="cursor-pointer py-2">{{ t('details') }}</summary>
          <dl>
            <template v-if="!unpriced">
              <template v-for="name in ACCOUNTS" :key="name">
                <Line
                  v-if="overview.by_account[name] != null"
                  :label="placeLabel(name)"
                  :value="usd(overview.by_account[name])"
                />
              </template>
            </template>
            <Line :label="t('wallet_at')" :value="dateTime(overview.freshness.as_of, zone)" />
            <Line :label="t('quotes_at')" :value="dateTime(overview.freshness.prices_at, zone)" />
            <Line
              :label="t('executions_at')"
              :value="dateTime(overview.freshness.executions_at, zone)"
            />
          </dl>
        </details>
      </div>
      <Chips
        :values="PERIODS"
        :selected="model.period.value"
        :label="(period) => t(period.label)"
        :name="t('history_title')"
        @select="(period) => trading.selectPeriod(period)"
      />
      <ReadStatus
        v-if="model.history.value.kind !== 'not_connected'"
        :model="model.history.value"
        :host="host"
        shape="chart"
        @retry="refresh"
      />
      <template v-if="history">
        <div v-if="change" class="grid gap-2 sm:grid-cols-3" data-testid="portfolio-change">
          <div
            v-for="line in [
              { label: t('balance_delta'), value: change.usd_delta, pct: change.pct },
              { label: t('balance_net'), value: change.net_flow_usd, pct: null },
              { label: t('balance_market'), value: change.market_usd, pct: change.market_pct },
            ]"
            :key="line.label"
            class="bg-muted/50 flex flex-wrap items-baseline gap-2 rounded-2xl px-3 py-2 sm:block"
          >
            <p class="text-muted-foreground me-auto text-xs">{{ line.label }}</p>
            <p class="font-medium tabular-nums" :class="sign(line.value)">
              <Figure :text="line.value == null ? null : usd(line.value, true)" />
              <span v-if="line.pct != null" class="text-sm">{{ percent(line.pct) }}</span>
            </p>
          </div>
        </div>
        <div v-if="interval" class="flex flex-wrap items-center justify-between gap-2 text-xs">
          <span class="text-muted-foreground">{{ interval }}</span>
          <button
            type="button"
            class="text-primary inline-flex items-center py-1"
            @click="host.navigate({ name: 'cashflow', ids: {} })"
          >
            {{ t('tab_cashflow') }}<ChevronRight class="size-4" />
          </button>
        </div>
        <p v-if="change && change.market_usd == null" class="text-warning text-sm">
          {{ t('balance_unknown') }}
        </p>
        <p v-else-if="!change && points.length" class="text-muted-foreground text-sm">
          {{ t('balance_incomparable') }}
        </p>
        <p v-if="history.points.some((point) => point.partial)" class="text-warning text-sm">
          {{ t('partial_history') }}
        </p>
        <p v-if="!points.length" class="text-muted-foreground text-sm">{{ t('history_empty') }}</p>
        <AreaChart
          v-else
          :points="points"
          :marks="marks"
          :notes="points.map((point) => (point.rebuilt ? t('point_rebuilt') : null))"
          :label="t('history_title')"
          :format-x="(x) => dateTime(new Date(x).toISOString(), zone)"
          :format-y="(y) => usd(y.toFixed(2))"
          :format-tick="(y, step) => `${axis(y, step)} $`"
        />
        <DataNotes :notes="[points.some((point) => point.rebuilt) && t('history_rebuilt')]" />
      </template>
    </section>

    <section v-if="overview" class="bg-card space-y-4 rounded-3xl border p-5 md:col-span-2">
      <div class="flex items-baseline justify-between gap-3">
        <h2 class="font-semibold">{{ t('holdings') }}</h2>
        <span class="text-muted-foreground text-xs">{{ t('price_change') }}</span>
      </div>
      <ShareBar
        v-if="shares"
        :items="shares"
        :label="t('holdings_share')"
        :others-label="t('others')"
      />
      <p v-else class="text-warning text-sm">{{ t('portfolio_shares_unknown') }}</p>
      <p v-if="!overview.balances.length" class="text-muted-foreground text-sm">
        {{ t('empty_balances') }}
      </p>
      <ul v-else class="divide-y" data-testid="balances">
        <li v-for="balance in overview.balances" :key="balance.coin">
          <button
            type="button"
            class="hover:bg-muted/50 flex w-full items-center gap-3 rounded-lg py-3 text-left"
            @click="openCoin(balance.coin)"
          >
            <span
              class="bg-muted text-muted-foreground flex size-9 shrink-0 items-center justify-center rounded-full text-xs font-semibold"
              aria-hidden="true"
              >{{ balance.coin.slice(0, 3) }}</span
            >
            <div class="min-w-0 flex-1">
              <p class="font-medium">{{ balance.coin }}</p>
              <p class="text-muted-foreground text-xs break-words tabular-nums">
                {{ amount(balance.quantity) }} · {{ price(balance.price_usd, 'USD') }}
                <template v-if="spread(balance)"> · {{ spread(balance) }}</template>
              </p>
            </div>
            <div class="text-right">
              <p class="font-medium tabular-nums">{{ usd(balance.usd_value) }}</p>
              <p
                :class="[
                  'text-xs tabular-nums',
                  sign(balance.market_day_change_pct) || 'text-muted-foreground',
                ]"
              >
                {{ percent(balance.market_day_change_pct) }}
              </p>
            </div>
            <ChevronRight class="text-muted-foreground size-4 shrink-0" />
          </button>
        </li>
      </ul>
    </section>

    <section
      v-if="overview?.earn.length"
      class="bg-card space-y-2 rounded-3xl border p-5 md:col-span-2"
    >
      <h2 class="font-semibold">{{ t('earn_title') }}</h2>
      <ul class="divide-y" data-testid="earn">
        <li
          v-for="position in overview.earn"
          :key="`${position.category}-${position.product_id}-${position.coin}`"
          class="py-2.5"
        >
          <p class="font-medium">
            {{
              t('earn_line', amount(position.amount), position.coin, earnLabel(position.category))
            }}
          </p>
          <p v-if="position.pnl" class="text-muted-foreground text-sm">
            {{ t('earn_pnl', amount(position.pnl), position.coin) }}
          </p>
        </li>
      </ul>
    </section>
  </div>
</template>
