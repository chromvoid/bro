<script setup lang="ts">
import { Settings } from '@lucide/vue'
import { useNow } from '@vueuse/core'
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import ScrollStrip from '@/components/ScrollStrip.vue'
import { SEGMENT_CHOSEN } from '@/components/segmented'
import { Input } from '@/components/ui/input'
import { Button } from '@/components/ui/button'
import type { PluginHost } from '@/plugins/api'
import { date } from './format'
import { t, type StringKey } from './labels'
import {
  PERIODS,
  TABS,
  TAB_OF,
  routeOf,
  screenOf,
  tradingFor,
  type Screen,
  type Tab,
} from './model'
import Chips from './parts/Chips.vue'
import FreshnessBadge from './parts/FreshnessBadge.vue'
import CashflowScreen from './screens/CashflowScreen.vue'
import CoinScreen from './screens/CoinScreen.vue'
import ConnectScreen from './screens/ConnectScreen.vue'
import OrdersScreen from './screens/OrdersScreen.vue'
import PnlScreen from './screens/PnlScreen.vue'
import PortfolioScreen from './screens/PortfolioScreen.vue'
import SyncScreen from './screens/SyncScreen.vue'
import TradesScreen from './screens/TradesScreen.vue'

const props = defineProps<{ host: PluginHost }>()
const trading = tradingFor(props.host)
onBeforeUnmount(() => trading.close())

const screen = computed(() => screenOf(props.host.route.value.name))
const coinInput = ref('')
const filtered = computed(() => ['trades', 'orders', 'history', 'cashflow'].includes(screen.value))
watch(
  () => [screen.value, props.host.route.value.ids.coin, props.host.route.value.ids.order] as const,
  ([value, coin, order]) => {
    coinInput.value = filtered.value ? (coin ?? '') : ''
    // Links from before the coin page named the coin on the positions screen.
    if (value === 'pnl' && coin) return props.host.navigate({ name: 'position', ids: { coin } })
    if (value === 'position') {
      if (!coin) return props.host.navigate({ name: 'pnl', ids: {} })
      trading.coin.select(coin)
    }
    trading.show(value, coinInput.value, value === 'trades' ? order : '')
  },
  { immediate: true },
)
trading.start() // after the route chose the screen: a link to one reads that one first
const liveOff = computed(
  () =>
    !trading.live.value &&
    props.host.capabilities.value.events.length > 0 &&
    screen.value !== 'connect',
)
const views = {
  portfolio: PortfolioScreen,
  orders: OrdersScreen,
  history: OrdersScreen,
  trades: TradesScreen,
  pnl: PnlScreen,
  position: CoinScreen,
  cashflow: CashflowScreen,
  sync: SyncScreen,
  connect: ConnectScreen,
}
/** Screens that share a tab, switched under it. */
const PAIRS: Partial<Record<Tab, readonly Screen[]>> = {
  trades: ['trades', 'orders', 'history'],
  settings: ['sync', 'connect'],
}
const tab = computed(() => TAB_OF[screen.value])
const pair = computed(() => PAIRS[tab.value] ?? null)
const current = computed(() => trading.model(screen.value))
const fresh = computed(() => current.value.freshness())
const zone = Intl.DateTimeFormat().resolvedOptions().timeZone
const accountIssue = computed(() =>
  ['auth_failed', 'key_expired', 'secret_unavailable'].includes(
    fresh.value?.connection_state ?? '',
  ),
)
const now = useNow({ interval: 30_000 })
const go = (target: Screen) => props.host.navigate({ name: routeOf(target), ids: {} })
function filter(target: Screen, coin = trading.filterCoin.value) {
  props.host.navigate({ name: routeOf(target), ids: coin ? { coin } : {} })
}
</script>

<template>
  <div class="space-y-4">
    <div class="flex items-center gap-2">
      <ScrollStrip
        as="nav"
        class="-ml-4 min-w-0 flex-1 pl-4 md:ml-0 md:pl-0"
        :aria-label="t('sections')"
      >
        <div class="bg-muted inline-flex w-max shrink-0 gap-1 rounded-xl p-1">
          <button
            v-for="item in TABS"
            :key="item"
            type="button"
            :aria-current="item === tab ? 'page' : undefined"
            :class="[
              'inline-flex h-9 items-center rounded-lg border border-transparent px-3 text-sm font-medium whitespace-nowrap transition-colors pointer-coarse:h-11',
              item === tab ? SEGMENT_CHOSEN : 'text-muted-foreground hover:text-foreground',
            ]"
            @click="go(item)"
          >
            {{ t(`tab_${item}` as StringKey) }}
          </button>
        </div>
      </ScrollStrip>
      <Button
        variant="ghost"
        size="icon"
        :aria-label="t('tab_settings')"
        :aria-current="tab === 'settings' ? 'page' : undefined"
        :class="['shrink-0', tab === 'settings' ? 'bg-muted' : '']"
        @click="go('sync')"
      >
        <Settings class="size-5" />
      </Button>
    </div>
    <div class="flex min-h-8 flex-wrap items-center justify-between gap-2">
      <Chips
        v-if="pair"
        :values="pair"
        :selected="screen"
        :label="(item) => t(item === 'orders' ? 'open_orders' : (`tab_${item}` as StringKey))"
        :name="t(`tab_${tab}` as StringKey)"
        @select="(target) => filter(target)"
      />
      <FreshnessBadge
        v-if="screen !== 'connect'"
        class="ms-auto"
        :freshness="fresh"
        :live="trading.live.value"
        :busy="current.busy.value"
        :now="now.getTime()"
        @refresh="trading.refresh()"
      />
    </div>
    <div
      v-if="fresh && screen !== 'sync' && screen !== 'connect'"
      class="text-warning text-sm empty:hidden"
    >
      <Button v-if="accountIssue" variant="outline" size="sm" @click="go('connect')">{{
        t('sync_action')
      }}</Button>
      <p v-else-if="liveOff">{{ t('live_off') }}</p>
      <p v-else-if="fresh.stream === 'reconnecting'">{{ t('sync_retry') }}</p>
      <p v-else-if="fresh.stream === 'down'">{{ t('sync_poll') }}</p>
      <button
        v-if="!fresh.history_complete && screen !== 'orders'"
        type="button"
        class="text-left"
        @click="go('sync')"
      >
        {{ t('sync_partial') }}
        <template v-if="fresh.coverage_from"
          >{{ t('available_since', date(fresh.coverage_from, zone)) }}.</template
        >
        <span class="underline">{{ t('details') }}</span>
      </button>
    </div>
    <template v-if="filtered">
      <div v-if="trading.filterOrder.value" class="flex flex-wrap items-center gap-2 text-sm">
        <span class="break-all">{{ t('order_filter', trading.filterOrder.value) }}</span>
        <Button variant="outline" size="sm" @click="filter(screen)">{{ t('reset_filter') }}</Button>
      </div>
      <template v-else>
        <Chips
          v-if="screen !== 'orders'"
          :values="PERIODS"
          :selected="trading.pnl.period.value"
          :label="(period) => t(period.label)"
          :name="t('period')"
          @select="(period) => trading.selectPeriod(period)"
        />
        <form
          class="flex flex-wrap items-center gap-2"
          @submit.prevent="filter(screen, coinInput.trim().toUpperCase())"
        >
          <Input
            v-model="coinInput"
            class="w-32 uppercase"
            pattern="[a-zA-Z0-9]{1,20}"
            maxlength="20"
            :aria-label="t('filter_coin')"
            :placeholder="t('filter_coin')"
          />
          <Button size="sm" variant="outline" type="submit">{{ t('filter_apply') }}</Button>
          <Button
            v-if="trading.filterCoin.value"
            size="sm"
            variant="ghost"
            type="button"
            @click="filter(screen, '')"
            >{{ t('reset_filter') }}</Button
          >
        </form>
      </template>
    </template>
    <component :is="views[screen]" :host="host" :trading="trading" />
  </div>
</template>
