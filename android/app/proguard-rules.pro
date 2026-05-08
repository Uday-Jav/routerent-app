# Keep Razorpay
-keep class com.razorpay.** { *; }
-dontwarn com.razorpay.**

# Places SDK pulls optional gRPC service providers that are not packaged on Android.
-dontwarn io.grpc.internal.DnsNameResolverProvider
-dontwarn io.grpc.internal.PickFirstLoadBalancerProvider
