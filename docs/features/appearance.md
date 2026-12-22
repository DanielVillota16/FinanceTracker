# Menta appearance

Start with the [theme](../../app/src/main/java/doug/financetracker/ui/theme), [MentaSummary](../../app/src/main/java/doug/financetracker/ui/screens/transactions/MentaSummary.kt) and [SpendingChart](../../app/src/main/java/doug/financetracker/ui/screens/transactions/SpendingChart.kt). Ring and Bars follow filters and exclude transfers. Ring assigns each expense once to the first alphabetical category. Off hides the chart.

[CategoryDialog](../../app/src/main/java/doug/financetracker/ui/components/CategoryDialog.kt) searches the [icon catalog](../../app/src/main/java/doug/financetracker/ui/components/CategoryIcons.kt). Categories reuse tags. Icon choices and chart mode are device preferences in [AppSettings](../../app/src/main/java/doug/financetracker/data/local/preferences/AppSettings.kt).

Check [English](../../app/src/main/res/values/strings.xml) and [Spanish](../../app/src/main/res/values-es/strings.xml), large fonts, touch targets and long amounts. Use [ChartTest](../../app/src/test/java/doug/financetracker/transactions/ChartTest.kt), `categoryChoice` and `chartOptions`.
