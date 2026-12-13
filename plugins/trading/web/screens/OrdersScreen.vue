<script setup lang="ts">
import { computed } from 'vue'
import type { PluginHost } from '@/plugins/api'
import { t } from '../labels'
import { valueOf, type Trading } from '../model'
import MoreButton from '../parts/MoreButton.vue'
import OrderRow from '../parts/OrderRow.vue'
import ReadStatus from '../parts/ReadStatus.vue'
import Section from '../parts/Section.vue'

const props = defineProps<{ host: PluginHost; trading: Trading }>()
const history = computed(() => props.host.route.value.name === 'history')
const model = computed(() => (history.value ? props.trading.orderHistory : props.trading.orders))
const page = computed(() => valueOf(model.value.page.value))
const refresh = () => void model.value.refresh()
</script>

<template>
  <Section :title="t(history ? 'orders_history' : 'open_orders')">
    <ReadStatus :model="model.page.value" :host="host" shape="list" @retry="refresh" />
    <template v-if="page">
      <p v-if="!page.items.length" class="text-muted-foreground text-sm">
        {{ t(history ? 'no_orders' : 'no_open_orders') }}
      </p>
      <ul
        v-else
        class="bg-card divide-y rounded-3xl border"
        :data-testid="history ? 'order-history' : 'open-orders'"
      >
        <OrderRow
          v-for="order in page.items"
          :key="order.order_id"
          :order="order"
          @fills="
            host.navigate({
              name: 'trades',
              ids: {
                order: order.order_id,
                ...(trading.filterCoin.value ? { coin: trading.filterCoin.value } : {}),
              },
            })
          "
        />
      </ul>
      <MoreButton
        v-if="page.next_cursor"
        :busy="model.loadingMore.value"
        :error="model.moreError.value"
        @more="model.more()"
      />
    </template>
  </Section>
</template>
