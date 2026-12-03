import Foundation
var route = ArrivalProgress()
func check(_ value: Bool, _ reason: String) {
    guard value else { fatalError(reason) }
}
for (distance, accuracy, age) in [(41.0, 5.0, 1.0), (5, 41, 1), (5, -1, 1), (5, 5, 16), (5, 5, -1)] {
    check(!route.arrive(distance: distance, radius: 40, accuracy: accuracy, age: age, count: 6), "Invalid fix unlocked stop")
}
check(!route.arrive(distance: 1, radius: 40, accuracy: 5, age: 1, count: 6, sheetBusy: true),
      "Arrival interrupted a manual sheet transition")
for index in 0..<6 {
    check(route.next == index, "Skipped a stop")
    check(route.arrive(distance: 40, radius: 40, accuracy: 40, age: 15, count: 6), "Inclusive boundary did not trigger")
    check(route.next == index, "Advanced before dismissal")
    check(!route.arrive(distance: 0, radius: 40, accuracy: 1, age: 0, count: 6), "Duplicate arrival")
    route.dismiss()
    route.dismiss()
}
check(route.next == 6, "Double dismissal advanced twice")
check(!route.arrive(distance: 0, radius: 40, accuracy: 0, age: 0, count: 6), "Reopened completed route")
print("All arrival checks passed")
