import 'package:demoApp/vguard_service.dart';
import 'package:firebase_remote_config/firebase_remote_config.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:firebase_core/firebase_core.dart';
import 'button_app.dart';

void main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await Firebase.initializeApp();

  final rc = FirebaseRemoteConfig.instance;
  await rc.setDefaults({
    'vguard_block_vos_errors':    true,
    'vguard_block_vguard_errors': true,
    'vguard_block_threats':       true,
    'show_promotion_button':      true,
  });
  await rc.setConfigSettings(RemoteConfigSettings(
    fetchTimeout: const Duration(seconds: 10),
    minimumFetchInterval: kDebugMode ? Duration.zero : const Duration(hours: 12),
  ));
  try {
    await rc.fetchAndActivate();
  } catch (e) {
    debugPrint('[main] RC fetch failed, using defaults (block): $e');
  }

  runApp(const MyApp());
}

class MyApp extends StatelessWidget {
  const MyApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
        builder: (context, child) => VGuardBlocker(child: child!),home: const TestScreen());
  }
}