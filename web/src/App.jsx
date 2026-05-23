import React, { useEffect, useMemo, useRef, useState } from 'react';
import ReactECharts from 'echarts-for-react';
import './App.css';

const SENSORS = [
  { id: 'ph', name: 'pH 值', unit: '', min: 6.5, max: 8.5, color: '#4fd1ff' },
  { id: 'nh3n', name: '氨氮', unit: 'mg/L', min: 0, max: 0.5, color: '#ffd666' },
  { id: 'temp', name: '水温', unit: '°C', min: 22, max: 30, color: '#ff9c6e' }
];

const MAX_POINTS = 60;

function formatTime(ts) {
  const d = new Date(ts);
  return [d.getHours(), d.getMinutes(), d.getSeconds()]
    .map((n) => String(n).padStart(2, '0'))
    .join(':');
}

function SensorCard({ sensor, history, latest }) {
  const data = history?.[sensor.id] || [];
  const current = latest?.[sensor.id] || data[data.length - 1];
  const isWarn = current
    ? current.value < sensor.min || current.value > sensor.max
    : false;

  const option = useMemo(() => {
    const xs = data.map((d) => formatTime(d.timestamp));
    const ys = data.map((d) => d.value);
    return {
      grid: { left: 36, right: 16, top: 20, bottom: 26 },
      tooltip: {
        trigger: 'axis',
        backgroundColor: 'rgba(15,30,70,0.9)',
        borderColor: sensor.color,
        textStyle: { color: '#fff' }
      },
      xAxis: {
        type: 'category',
        data: xs,
        axisLine: { lineStyle: { color: '#3a5a9b' } },
        axisLabel: { color: '#9fb4d9', fontSize: 10 }
      },
      yAxis: {
        type: 'value',
        min: 'dataMin',
        axisLine: { lineStyle: { color: '#3a5a9b' } },
        axisLabel: { color: '#9fb4d9', fontSize: 10 },
        splitLine: { lineStyle: { color: 'rgba(58,90,155,0.3)' } }
      },
      series: [
        {
          type: 'line',
          data: ys,
          smooth: true,
          showSymbol: false,
          lineStyle: { color: sensor.color, width: 2 },
          areaStyle: {
            color: {
              type: 'linear',
              x: 0,
              y: 0,
              x2: 0,
              y2: 1,
              colorStops: [
                { offset: 0, color: sensor.color + 'AA' },
                { offset: 1, color: sensor.color + '00' }
              ]
            }
          },
          markLine: {
            silent: true,
            symbol: 'none',
            lineStyle: { color: '#ff6b6b', type: 'dashed', width: 1 },
            label: { color: '#ff6b6b', fontSize: 10 },
            data: [
              { name: '下限', yAxis: sensor.min },
              { name: '上限', yAxis: sensor.max }
            ]
          }
        }
      ]
    };
  }, [data, sensor.color, sensor.min, sensor.max]);

  return (
    <div className={`panel panel-${sensor.id}`}>
      <div className="panel-title">
        <h3>
          {sensor.name}
          <span style={{ marginLeft: 8, fontSize: 11, color: '#9fb4d9' }}>
            阈值 {sensor.min} ~ {sensor.max} {sensor.unit}
          </span>
        </h3>
        <span className={`value ${isWarn ? 'warn' : ''}`}>
          {current ? current.value.toFixed(2) : '--'}
          <span style={{ fontSize: 12, color: '#9fb4d9', marginLeft: 4 }}>
            {sensor.unit}
          </span>
        </span>
      </div>
      <div className="panel-chart">
        <ReactECharts option={option} style={{ height: '100%', width: '100%' }} />
      </div>
    </div>
  );
}

export default function App() {
  const [latest, setLatest] = useState({});
  const [history, setHistory] = useState({});
  const [alarms, setAlarms] = useState([]);
  const [logs, setLogs] = useState([]);
  const [now, setNow] = useState(new Date());
  const [connected, setConnected] = useState(false);
  const [busyAction, setBusyAction] = useState(null);
  const esRef = useRef(null);

  useEffect(() => {
    const t = setInterval(() => setNow(new Date()), 1000);
    return () => clearInterval(t);
  }, []);

  useEffect(() => {
    fetch('/api/history')
      .then((r) => r.json())
      .then((d) => setHistory(d || {}))
      .catch(() => {});
    fetch('/api/latest')
      .then((r) => r.json())
      .then((d) => setLatest(d || {}))
      .catch(() => {});
    fetch('/api/alarms')
      .then((r) => r.json())
      .then((d) => setAlarms(d || []))
      .catch(() => {});
    fetch('/api/control-logs')
      .then((r) => r.json())
      .then((d) => setLogs(d || []))
      .catch(() => {});
  }, []);

  useEffect(() => {
    let retryTimer = null;
    const connect = () => {
      const es = new EventSource('/api/stream/sensor');
      esRef.current = es;
      es.onopen = () => setConnected(true);
      es.onerror = () => {
        setConnected(false);
        es.close();
        retryTimer = setTimeout(connect, 3000);
      };
      es.addEventListener('sensor', (ev) => {
        try {
          const payload = JSON.parse(ev.data);
          if (payload.type === 'sensor' && payload.data) {
            const d = payload.data;
            setLatest((prev) => ({ ...prev, [d.sensorId]: d }));
            setHistory((prev) => {
              const list = prev[d.sensorId] ? [...prev[d.sensorId]] : [];
              list.push(d);
              if (list.length > MAX_POINTS) list.shift();
              return { ...prev, [d.sensorId]: list };
            });
            if (payload.alarm) {
              setAlarms((prev) => [payload.alarm, ...prev].slice(0, 50));
            }
          }
        } catch (e) {
          console.warn('parse event failed', e);
        }
      });
      es.addEventListener('control', (ev) => {
        try {
          const payload = JSON.parse(ev.data);
          if (payload.data) {
            setLogs((prev) => [payload.data, ...prev].slice(0, 20));
          }
        } catch (e) {}
      });
    };
    connect();
    return () => {
      esRef.current?.close();
      if (retryTimer) clearTimeout(retryTimer);
    };
  }, []);

  const handleControl = async (action) => {
    setBusyAction(action);
    try {
      const res = await fetch(`/api/control/${action}`, { method: 'POST' });
      const json = await res.json();
      if (json?.log) {
        setLogs((prev) => [json.log, ...prev].slice(0, 20));
      }
    } catch (e) {
      console.error(e);
    } finally {
      setBusyAction(null);
    }
  };

  return (
    <div className="app">
      <div className="header">
        <h1>🐟 鱼缸水质智能监控大屏</h1>
        <div style={{ display: 'flex', alignItems: 'center', gap: 24 }}>
          <span className="status">
            <span className={`status-dot ${connected ? '' : 'off'}`} />
            {connected ? '实时连接中' : '连接断开，重试中…'}
          </span>
          <span className="time">
            {now.toLocaleDateString('zh-CN')} {now.toLocaleTimeString('zh-CN')}
          </span>
        </div>
      </div>

      <div className="main">
        {SENSORS.map((s) => (
          <SensorCard key={s.id} sensor={s} history={history} latest={latest} />
        ))}

        <div className="panel panel-alarm">
          <div className="panel-title">
            <h3>⚠ 报警记录</h3>
            <span style={{ fontSize: 12, color: '#9fb4d9' }}>
              共 {alarms.length} 条
            </span>
          </div>
          <div className="alarm-list">
            {alarms.length === 0 ? (
              <div className="alarm-empty">暂无报警，水质一切正常 🌊</div>
            ) : (
              alarms.map((a) => (
                <div className="alarm-item" key={a.id}>
                  <div className="t">
                    [{a.level}] {a.createdAt?.replace('T', ' ').slice(0, 19)}
                  </div>
                  <div className="msg">{a.message}</div>
                </div>
              ))
            )}
          </div>
        </div>

        <div className="panel panel-control">
          <div className="panel-title">
            <h3>🎮 远程控制</h3>
          </div>
          <div className="control-area">
            <div className="control-buttons">
              <button
                className="btn danger"
                disabled={busyAction != null}
                onClick={() => handleControl('drain')}
              >
                ▼ 开始排水
              </button>
              <button
                className="btn warn"
                disabled={busyAction != null}
                onClick={() => handleControl('fill')}
              >
                ▲ 开始加水
              </button>
              <button
                className="btn stop"
                style={{ gridColumn: '1 / -1' }}
                disabled={busyAction != null}
                onClick={() => handleControl('stop')}
              >
                ■ 停止操作
              </button>
            </div>
            <div style={{ fontSize: 12, color: '#9fb4d9' }}>操作日志：</div>
            <div className="log-list">
              {logs.length === 0 ? (
                <div style={{ color: '#9fb4d9' }}>暂无操作</div>
              ) : (
                logs.map((l) => (
                  <div className="log-item" key={l.id}>
                    [{l.createdAt?.replace('T', ' ').slice(0, 19)}] {l.action} -{' '}
                    {l.status} by {l.operator}
                  </div>
                ))
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
