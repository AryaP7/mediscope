/* MediScope — Chart.js dashboard renderer */
(function () {
  'use strict';

  var C = {
    temp   : '#e74c3c',
    hr     : '#3d8ef8',
    sbp    : '#e67e22',
    dbp    : '#f1c40f',
    spo2   : '#2ecc71',
    grid   : 'rgba(255,255,255,0.12)',
    tick   : '#6a7a90',
    legend : '#aabbd0'
  };

  function pad(n) { return n < 10 ? '0' + n : '' + n; }

  function tickFmt(val) {
    var d = new Date(val);
    return pad(d.getMonth() + 1) + '/' + pad(d.getDate())
         + ' ' + pad(d.getHours()) + ':' + pad(d.getMinutes());
  }

  function xScale() {
    return {
      type: 'linear',
      ticks: {
        color: C.tick,
        maxTicksLimit: 12,
        maxRotation: 0,
        autoSkip: true,
        callback: tickFmt
      },
      grid:   { color: C.grid },
      border: { display: true, color: 'rgba(255,255,255,0.20)', width: 1 }
    };
  }

  function yScale(extra) {
    var s = {
      ticks:  { 
        color: C.tick,
        maxTicksLimit: 10
      },
      grid:   { color: C.grid },
      border: { display: true, color: 'rgba(255,255,255,0.20)', width: 1 }
    };
    if (extra) Object.assign(s, extra);
    return s;
  }

  var tooltipPlugin = {
    backgroundColor: '#161923',
    titleColor: '#d0d8e8',
    bodyColor:  '#aabbd0',
    borderColor:'#3d5080',
    borderWidth: 1,
    callbacks: {
      title: function (items) {
        return items.length ? new Date(items[0].parsed.x).toLocaleString() : '';
      }
    }
  };

  function legendPlugin() {
    return { labels: { color: C.legend, boxWidth: 10, padding: 8, font: { size: 11 } } };
  }

  function makeChart(id, datasets, yExtra) {
    var ctx = document.getElementById(id);
    if (!ctx) return null;
    return new Chart(ctx, {
      type: 'line',
      data: { datasets: datasets },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        animation: { duration: 250 },
        parsing: false,
        interaction: { mode: 'index', intersect: false },
        layout: { padding: { top: 4, right: 6, bottom: 2, left: 2 } },
        scales: {
          x: xScale(),
          y: yScale(yExtra)
        },
        plugins: {
          legend:  legendPlugin(),
          tooltip: tooltipPlugin
        }
      }
    });
  }

  function ds(label, data, color) {
    return {
      label: label,
      data: data,
      borderColor: color,
      backgroundColor: 'transparent',
      borderWidth: 2,
      pointRadius: 0,
      pointHoverRadius: 6,
      tension: 0.1,
      parsing: false
    };
  }

  var charts = {};

  function initCharts() {
    charts.temp = makeChart('temp',
      [ds('Temp (°C)', [], C.temp)],
      { suggestedMin: 35, suggestedMax: 42 });

    charts.hr = makeChart('hr',
      [ds('HR (bpm)', [], C.hr)],
      { suggestedMin: 40, suggestedMax: 160 });

    charts.bp = makeChart('bp', [
      ds('Systolic',  [], C.sbp),
      ds('Diastolic', [], C.dbp)
    ], { suggestedMin: 50, suggestedMax: 200 });

    charts.spo2 = makeChart('spo2',
      [ds('SpO₂ (%)', [], C.spo2)],
      { suggestedMin: 80, suggestedMax: 100 });
  }

  function setData(chart, arrays) {
    if (!chart) return;
    arrays.forEach(function (arr, i) {
      if (chart.data.datasets[i]) {
        chart.data.datasets[i].data = arr;
        chart.data.datasets[i].pointRadius = arr.length > 80 ? 0 : 3;
      }
    });
    chart.update('none');
  }

  /* ── Stats helpers ── */
  function computeStats(pts) {
    if (!pts || !pts.length) return null;
    var mn = pts[0].y, mx = pts[0].y, sum = 0;
    for (var i = 0; i < pts.length; i++) {
      sum += pts[i].y;
      if (pts[i].y < mn) mn = pts[i].y;
      if (pts[i].y > mx) mx = pts[i].y;
    }
    var now = pts[pts.length - 1].y;
    var span = Math.max(2, Math.round(pts.length * 0.08));
    var tail = 0, head = 0;
    for (var k = 0; k < span; k++) {
      tail += pts[pts.length - 1 - k].y;
      head += pts[k].y;
    }
    tail /= span; head /= span;
    var delta = tail - head;
    var threshold = (mx - mn) * 0.05;
    var trend = Math.abs(delta) < threshold ? '\u2192' : (delta > 0 ? '\u2191' : '\u2193');
    return { now: now, avg: sum / pts.length, min: mn, max: mx, trend: trend };
  }

  function fmt(v, dec) {
    return (v === null || v === undefined) ? '\u2014' : parseFloat(v).toFixed(dec);
  }

  function updateStats(prefix, pts, dec) {
    var s = computeStats(pts);
    if (!s) return;
    var el;
    el = document.getElementById('now-'   + prefix); if (el) el.textContent = fmt(s.now, dec);
    el = document.getElementById('avg-'   + prefix); if (el) el.textContent = fmt(s.avg, dec);
    el = document.getElementById('min-'   + prefix); if (el) el.textContent = fmt(s.min, dec);
    el = document.getElementById('max-'   + prefix); if (el) el.textContent = fmt(s.max, dec);
    el = document.getElementById('trend-' + prefix);
    if (el) {
      el.textContent = s.trend;
      el.style.color = s.trend === '\u2191' ? '#e74c3c'
                     : s.trend === '\u2193' ? '#3d8ef8'
                     : '#6a7a90';
    }
  }

  window.renderAll = function (data) {
    var noData = document.getElementById('no-data');
    var grid   = document.getElementById('chart-grid');
    if (!data || !data.readings || !data.readings.length) {
      noData.style.display = 'flex';
      grid.style.display   = 'none';
      return;
    }
    noData.style.display = 'none';
    grid.style.display   = 'grid';

    var r = data.readings;

    var tempPts = r.map(function(v){ return {x:v.t, y:v.temp}; });
    var hrPts   = r.map(function(v){ return {x:v.t, y:v.hr};   });
    var sbpPts  = r.map(function(v){ return {x:v.t, y:v.sbp};  });
    var dbpPts  = r.map(function(v){ return {x:v.t, y:v.dbp};  });
    var spo2Pts = r.map(function(v){ return {x:v.t, y:v.spo2}; });

    setData(charts.temp,  [tempPts]);
    setData(charts.hr,    [hrPts]);
    setData(charts.bp,    [sbpPts, dbpPts]);
    setData(charts.spo2,  [spo2Pts]);

    updateStats('temp', tempPts, 1);
    updateStats('hr',   hrPts,   0);
    updateStats('spo2', spo2Pts, 1);

    var sbpStats = computeStats(sbpPts);
    var dbpStats = computeStats(dbpPts);
    var el;
    if (sbpStats) {
      el = document.getElementById('now-sbp');  if (el) el.textContent = fmt(sbpStats.now, 0);
      el = document.getElementById('avg-sbp');  if (el) el.textContent = fmt(sbpStats.avg, 0);
    }
    if (dbpStats) {
      el = document.getElementById('now-dbp');  if (el) el.textContent = fmt(dbpStats.now, 0);
      el = document.getElementById('avg-dbp');  if (el) el.textContent = fmt(dbpStats.avg, 0);
    }
    if (sbpStats) {
      el = document.getElementById('trend-sbp');
      if (el) {
        el.textContent = sbpStats.trend;
        el.style.color = sbpStats.trend === '\u2191' ? '#e74c3c'
                       : sbpStats.trend === '\u2193' ? '#3d8ef8'
                       : '#6a7a90';
      }
    }

    if (window.bridge) window.bridge.log('renderAll ' + r.length + ' pts');
  };

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initCharts);
  } else {
    initCharts();
  }
})();
