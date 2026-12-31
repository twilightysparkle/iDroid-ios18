// SPDX-License-Identifier: GPL-3.0-or-later

#import <UIKit/UIKit.h>
#import <objc/runtime.h>

#include <stdlib.h>
#include <string.h>

@protocol HomeClockIcon
- (CADisplayLink *)displayLink;
- (void)setDisplayLink:(CADisplayLink *)link;
- (void)_resetTickTimer;
- (void)updateUnanimated;
@end

static void (*nativeClockDisplayLink)(id, SEL);
static void (*nativeClockTimerFired)(Class, SEL, CADisplayLink *);
static void (*nativeClockIconFired)(id, SEL, NSDateComponents *, NSUInteger);

static BOOL isPhoneOrPad(void) {
    // The graphics bundle also loads in processes that do not link UIKit.
    Class device = objc_lookUpClass("UIDevice");
    UIUserInterfaceIdiom idiom = device ? [[device currentDevice] userInterfaceIdiom]
                                        : UIUserInterfaceIdiomUnspecified;
    return idiom == UIUserInterfaceIdiomPhone || idiom == UIUserInterfaceIdiomPad;
}

static void resetClockIconDisplayLink(id<HomeClockIcon> icon, SEL selector) {
    if (!isPhoneOrPad()) {
        nativeClockDisplayLink(icon, selector);
        return;
    }

    CADisplayLink *link = [icon displayLink];
    if (link) {
        [link invalidate];
        [icon setDisplayLink:nil];
    }
    // SpringBoardHome's tick timer updates the hands at the next whole second
    // and re-arms itself. SpringBoardHome still owns the icon's visibility,
    // clock-change notifications and animation teardown.
    [icon _resetTickTimer];
}

// iOS 18 has no tick timer: one display link, the class's, moves the hands of every clock icon
// about ten times a second. It is held here from each move to the next whole second.
// SpringBoardHome still starts it with the first icon and ends it with the last, and a link
// it has ended fires no more.
static void clockTimerFired(Class clockIcon, SEL selector, CADisplayLink *link) {
    nativeClockTimerFired(clockIcon, selector, link);
    if (!isPhoneOrPad()) return;
    link.paused = YES;
    CFAbsoluteTime now = CFAbsoluteTimeGetCurrent();
    NSTimer *next = [NSTimer timerWithTimeInterval:floor(now) + 1 - now repeats:NO
                                             block:^(NSTimer *timer) {
        (void)timer;
        link.paused = NO;
    }];
    [[NSRunLoop mainRunLoop] addTimer:next forMode:NSRunLoopCommonModes];
}

// SpringBoardHome moves the hour and minute hands once in so many calls, which at one a second
// is once a minute: place all three instead.
static void clockIconFired(id<HomeClockIcon> icon, SEL selector, NSDateComponents *components,
                           NSUInteger flags) {
    if (isPhoneOrPad()) [icon updateUnanimated];
    else nativeClockIconFired(icon, selector, components, flags);
}

static BOOL hasType(Method method, const char *type) {
    return method && !strcmp(method_getTypeEncoding(method), type);
}

static void installClockTimerTicking(Class clockIcon) {
    Method fired = class_getClassMethod(clockIcon, sel_registerName("_timerFired:"));
    Method iconFired = class_getInstanceMethod(clockIcon,
                                               sel_registerName("_timerFiredWithComponents:flags:"));
    if (!hasType(fired, "v24@0:8@16") || !hasType(iconFired, "v32@0:8@16Q24") ||
        !hasType(class_getInstanceMethod(clockIcon, @selector(updateUnanimated)), "v16@0:8"))
        return;
    nativeClockTimerFired = (void *)method_getImplementation(fired);
    nativeClockIconFired = (void *)method_getImplementation(iconFired);
    method_setImplementation(iconFired, (IMP)clockIconFired);
    method_setImplementation(fired, (IMP)clockTimerFired);
}

__attribute__((constructor)) static void installClockIconTicking(void) {
    if (strcmp(getprogname(), "SpringBoard")) return;

    Class clockIcon = objc_lookUpClass("SBHClockApplicationIconImageView");
    SEL resetDisplayLink = sel_registerName("_resetDisplayLink");
    Method method = class_getInstanceMethod(clockIcon, resetDisplayLink);
    if (!method) {
        installClockTimerTicking(clockIcon);
        return;
    }
    const struct { SEL name; const char *type; } required[] = {
        {resetDisplayLink, "v16@0:8"},
        {@selector(_resetTickTimer), "v16@0:8"},
        {@selector(displayLink), "@16@0:8"},
        {@selector(setDisplayLink:), "v24@0:8@16"},
    };
    // Check the SpringBoardHome ABI before installing the clock icon hook.
    for (size_t i = 0; i < sizeof required / sizeof *required; ++i) {
        Method candidate = class_getInstanceMethod(clockIcon, required[i].name);
        if (!candidate || strcmp(method_getTypeEncoding(candidate), required[i].type)) return;
    }
    nativeClockDisplayLink = (void *)method_getImplementation(method);
    if (!class_addMethod(clockIcon, resetDisplayLink, (IMP)resetClockIconDisplayLink,
                         method_getTypeEncoding(method)))
        method_setImplementation(method, (IMP)resetClockIconDisplayLink);
}
