'use strict';
const $ = id => document.getElementById(id);
const labels = ['未支付', '已确认', '已取消 · 退款记账', '已支付'];
const colors = ['pending', '', 'canceled', 'paid'];
const ops = {payorder:'支付记账', confirmOrder:'确认订单', cancelOrder:'取消并记退款', deleteOrder:'软删除'};
let catalog, product, orders = [], current, busy = false, stale = false;

function node(tag, text, cls = '') {
  const el = document.createElement(tag);
  el.className = cls;
  el.textContent = text;
  return el;
}
function button(text, action, cls) {
  const b = node('button', text, cls);
  b.type = 'button';
  b.onclick = () => run(action);
  return b;
}
function notice(text, error = false) {
  $('notice').textContent = text;
  $('notice').className = error ? 'error' : '';
}
function log(title, path, method, status, input, output) {
  const row = node('details', '');
  const summary = node('summary', '');
  summary.append(node('small', new Date().toLocaleTimeString('zh-CN', {hour12:false})),
    node('span', title), node('code', method + ' ' + path),
    node('span', String(status), 'status' + (status === 200 ? '' : ' fail')));
  row.append(summary, node('pre', JSON.stringify({请求体:input ?? null, 响应:output}, null, 2)));
  $('events').prepend(row);
  if ($('events').childElementCount > 30) $('events').lastChild.remove();
}
async function api(title, path, method = 'GET', input) {
  const timer = new AbortController();
  const timeout = setTimeout(() => timer.abort(), 10000);
  let response, output;
  try {
    response = await fetch(path, {method, cache:'no-store', signal:timer.signal,
      headers:input ? {'Content-Type':'application/json'} : {}, body:JSON.stringify(input)});
    const body = await response.text();
    try { output = JSON.parse(body); } catch { output = body; }
  } catch {
    log(title, path, method, '中断', input, '未收到完整响应');
    throw Error('请求中断，请刷新核对订单后再操作。');
  } finally {
    clearTimeout(timeout);
  }
  if (title) log(title, path, method, response.status, input, output);
  if (!response.ok) throw Error('HTTP ' + response.status + ' · ' + (output?.message || '操作未完成'));
  return output;
}
function lock(value) {
  busy = value;
  document.querySelectorAll('button, input').forEach(b => b.disabled = value || stale);
  $('details').disabled ||= !current;
  $('create').querySelector('button').disabled ||= !product?.active;
}
async function run(action) {
  if (busy || stale) return;
  lock(true);
  try {
    await action();
  } catch (err) {
    notice(err.message, true);
  } finally {
    lock(false);
  }
}
function estimate() {
  const n = $('quantity').valueAsNumber;
  $('amount').textContent = product && $('quantity').validity.valid
    ? '¥ ' + (Number(product.price) * n).toFixed(2) : '—';
}
function state(o) { return node('span', labels[o.state] || '未知状态', 'tag ' + colors[o.state]); }
function render() {
  $('count').textContent = orders.length;
  $('orders').replaceChildren();
  if (!orders.length) $('orders').append(node('p', '本店暂无订单，可在上方创建。', 'empty'));
  for (const o of orders) {
    const b = button('', async () => {
      current = o;
      render();
      await details();
    }, 'row');
    b.setAttribute('aria-pressed', current?.id === o.id);
    b.append(node('span', '订单 #' + o.id), node('small', new Date(o.createTime).toLocaleTimeString('zh-CN', {hour12:false})), state(o));
    $('orders').append(b);
  }
  $('detail').replaceChildren();
  $('actions').replaceChildren();
  $('current').textContent = current ? '订单 #' + current.id + ' · 明细' : '订单明细';
  if (!current) {
    $('detail').append(node('p', '选择订单后查看商品和可用操作。', 'empty'));
    return;
  }
  const meta = node('div', '', 'meta');
  meta.append(state(current), node('small', product.shopName + ' · 顾客 #' + current.customerId + ' · 状态码 ' + current.state));
  $('detail').append(meta);
  if (!current.orderDetails.length) $('detail').append(node('p', '此订单没有明细。', 'item'));
  for (const item of current.orderDetails) {
    const row = node('div', '', 'item');
    row.append(node('b', item.itemName ?? '旧明细'), node('span', (item.price ? '¥ ' + item.price : '无标价') + ' × ' + item.quantity),
      node('small', item.source + ' #' + item.id));
    $('detail').append(row);
  }
  const act = (name, cls) => button(ops[name], () => mutate([name]), cls);
  if (current.state === 0) {
    $('actions').append(act('payorder','primary'), act('deleteOrder'),
      button('并发两次支付', () => mutate(['payorder','payorder']), 'race'));
  } else if (current.state === 3) {
    $('actions').append(act('confirmOrder','primary'), act('cancelOrder'),
      button('并发确认与取消', () => mutate(['confirmOrder','cancelOrder']), 'race'));
  } else {
    const retry = current.state === 1 ? 'cancelOrder' : 'confirmOrder';
    $('actions').append(node('small', '已到终态'), button('验证冲突 · 再' + ops[retry], () => mutate([retry]), 'race'));
  }
}
async function checkDemo() {
  const live = await api('', '/demo/catalog');
  if (catalog.session !== live.session) {
    stale = true;
    throw Error('演示库已重启，请重新加载页面。');
  }
}
async function reload(target) {
  orders = (await api('读取' + product.shopName + '订单', '/order/shop/orders?shopId=' + product.shopId)).reverse();
  current = orders.find(o => o.id === target) || orders[0];
  render();
}
async function choose(item) {
  product = item;
  current = undefined;
  orders = [];
  render();
  $('product').textContent = item.name;
  $('price').textContent = '¥ ' + item.price;
  estimate();
  for (const b of $('shops').children) b.setAttribute('aria-pressed', b.dataset.id === String(item.id));
  await reload();
  notice(item.shopName + ' · 共 ' + orders.length + ' 笔可见订单');
}
async function details() {
  current.orderDetails = await api('查询明细 #' + current.id,
    '/lineItem/getLineItemsInfoForOrder?orderId=' + current.id, 'POST');
  render();
  notice('已从明细接口读取订单 #' + current.id + '，共 ' + current.orderDetails.length + ' 项。');
}
async function create() {
  await checkDemo();
  const text = await api('创建订单', '/order/create', 'POST', {
    customerId:catalog.customerId, shopId:product.shopId,
    items:[{shopItemId:product.id, quantity:$('quantity').valueAsNumber}]
  });
  const match = String(text).match(/(\d+)\s*$/);
  await reload(match && Number(match[1]));
  notice(String(text));
}
async function mutate(names) {
  await checkDemo();
  const id = current.id;
  const results = await Promise.allSettled(names.map(name =>
    api(ops[name] + ' #' + id, '/order/' + name + '?orderId=' + id, 'POST')));
  // Always use the server's state, including after a conflict or lost response.
  await reload(id);
  const final = orders.find(o => o.id === id);
  const outcomes = results.map((r,i) => ops[names[i]] + ' ' +
    (r.status === 'fulfilled' && r.value === true ? '成功' : r.reason?.message ?? '未更新'));
  notice('订单 #' + id + '　' + outcomes.join('　/　') + '　·　回查' +
    (final ? '「' + labels[final.state] + '」' : '已从列表隐藏'),
    results.some(r => r.status === 'rejected'));
}
$('create').onsubmit = e => { e.preventDefault(); run(create); };
$('quantity').oninput = estimate;
$('refresh').onclick = () => run(async () => {
  await checkDemo();
  await reload(current?.id);
  notice('已刷新' + product.shopName + '订单。');
});
$('details').onclick = () => run(details);
run(async () => {
  catalog = await api('读取演示商品', '/demo/catalog');
  for (const item of catalog.products) {
    const b = button(item.shopName, () => choose(item));
    b.dataset.id = item.id;
    $('shops').append(b);
  }
  await choose(catalog.products[0]);
});
