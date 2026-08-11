import 'dart:async';
import 'package:firebase_remote_config/firebase_remote_config.dart';
import 'package:flutter/material.dart';

class TestScreen extends StatefulWidget {
  const TestScreen({super.key});

  @override
  State<TestScreen> createState() => _TestScreenState();
}

class _TestScreenState extends State<TestScreen> {
  final _rc = FirebaseRemoteConfig.instance;

  StreamSubscription<RemoteConfigUpdate>? _sub;

  bool _showButton = false;
  String _status = 'loading...';

  @override
  void initState() {
    super.initState();
    _setup();
  }

  @override
  void dispose() {
    _sub?.cancel();
    super.dispose();
  }

  Future<void> _setup() async {
    await _refresh();
    _listenForUpdates();
  }

  void _listenForUpdates() {
    _sub = _rc.onConfigUpdated.listen((event) async {
      debugPrint('Config! keys: ${event.updatedKeys}');

      await _rc.activate();
      final value = _rc.getBool('show_promotion_button');

      if (!mounted) return;
      setState(() {
        _showButton = value;
        _status = 'realtime update  |  value = $value';
      });
    });
  }

  Future<void> _refresh() async {
    try {
      final updated = await _rc.fetchAndActivate();
      final value = _rc.getBool('show_promotion_button');

      debugPrint('--- Remote Config ---');
      debugPrint('new value: $updated');
      debugPrint('status: ${_rc.lastFetchStatus}');
      debugPrint('value: $value');
      debugPrint('keys: ${_rc.getAll().keys}');
      debugPrint('source: ${_rc.getAll()['show_promotion_button']?.source}');

      if (!mounted) return;
      setState(() {
        _showButton = value;
        _status = '${_rc.lastFetchStatus.name}  |  value = $value';
      });
    } catch (e) {
      debugPrint('fetch fail: $e');
      if (!mounted) return;
      setState(() => _status = 'error: $e');
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Remote Config test')),
      body: Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Text(_status, textAlign: TextAlign.center),
              const SizedBox(height: 40),
              if (_showButton)
                ElevatedButton(
                  onPressed: () {},
                  child: const Text('Active'),
                )
              else
                const Text(
                '(not Active)',
                  style: TextStyle(color: Colors.grey),
                ),
            ],
          ),
        ),
      ),
      floatingActionButton: FloatingActionButton(
        onPressed: _refresh,
        child: const Icon(Icons.refresh),
      ),
    );
  }
}