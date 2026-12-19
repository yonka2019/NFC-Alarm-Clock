package com.nfcalarmclock.wakey

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.nfcalarmclock.alarm.NacAlarmViewModel
import com.nfcalarmclock.alarm.db.NacAlarm
import com.nfcalarmclock.log.NacLog
import com.nfcalarmclock.shared.NacSharedPreferences
import com.nfcalarmclock.statistics.NacAlarmStatisticViewModel
import com.nfcalarmclock.system.NacCalendar
import com.nfcalarmclock.system.scheduler.NacScheduler
import com.nfcalarmclock.wakey.core.SettingsStore
import com.nfcalarmclock.wakey.ui.WakeyApp
import dagger.hilt.android.AndroidEntryPoint
import java.time.ZonedDateTime

/**
 * Sleep tab: hosts Wakey, the sleep-cycle calculator, as is.
 *
 * Only change from Wakey: tapping a result adds a one-time NFC Alarm Clock alarm
 * instead of handing off to the system Clock app.
 */
@AndroidEntryPoint
class NacWakeyFragment
	: Fragment()
{

	/**
	 * Alarm view model. Activity scoped, so an insert survives a quick tab switch.
	 */
	private val alarmViewModel: NacAlarmViewModel by activityViewModels()

	/**
	 * Statistic view model.
	 */
	private val statisticViewModel: NacAlarmStatisticViewModel by activityViewModels()

	/**
	 * Create the view.
	 */
	override fun onCreateView(
		inflater: LayoutInflater,
		container: ViewGroup?,
		savedInstanceState: Bundle?
	): View
	{
		val store = SettingsStore(requireContext().applicationContext)

		return ComposeView(requireContext()).apply {
			setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
			setContent { WakeyApp(store, onSetAlarm = ::addAlarm) }
		}
	}

	/**
	 * Add a one-time alarm at the next occurrence of the time. Every other option
	 * comes from the default alarm settings.
	 */
	private fun addAlarm(at: ZonedDateTime, label: String)
	{
		// Application context: the insert callback can run after this view is gone
		val context = requireContext().applicationContext
		val alarm = NacAlarm.build(NacSharedPreferences(context))
			.apply {
				hour = at.hour
				minute = at.minute
				name = label
				days = NacCalendar.Day.NONE
				shouldRepeat = false
				date = ""
			}

		NacLog.i("Wakey adding alarm at ${at.toLocalTime()} | $label")

		alarmViewModel.insert(alarm) {
			statisticViewModel.insertCreated()
			NacScheduler.update(context, alarm)
		}
	}

}
