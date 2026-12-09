package com.smartcalendar.app.ui;

import com.smartcalendar.app.AppConfig;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.animation.Transition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Bounds;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;

/** Hiệu ứng UI ngắn, không đụng đến lịch, SQLite hay các Hadoop job. */
public final class UiAnimations {
    private UiAnimations() {}

    private static final Interpolator EASE_OUT_EXPO = Interpolator.SPLINE(0.16, 1, 0.3, 1);
    /** Có độ nảy nhẹ (overshoot) để nút "bật" lại sau khi nhả chuột. */
    private static final Interpolator SPRING = new Interpolator() {
        @Override
        protected double curve(double t) {
            // easeOutBack: vượt nhẹ quá đích rồi quay về (SPLINE của JavaFX không cho vượt khoảng [0,1]).
            double c1 = 1.70158, c3 = c1 + 1;
            return 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2);
        }
    };

    private static boolean reduced(AppConfig cfg) {
        return cfg != null && cfg.getBool("reduceMotion", false);
    }

    // ------------------------------------------------------------------
    // Vào màn hình
    // ------------------------------------------------------------------

    public static void enter(Node node, AppConfig cfg) {
        enter(node, cfg, 0, 8);
    }

    /** Fade + dịch nhẹ; delayMillis hỗ trợ cho các thẻ xuất hiện lần lượt. */
    public static void enter(Node node, AppConfig cfg, double delayMillis, double offsetY) {
        if (node == null) return;

        boolean reduceMotion = reduced(cfg);
        Duration delay = Duration.millis(reduceMotion ? 0 : Math.max(0, delayMillis));
        Duration duration = Duration.millis(reduceMotion ? 55 : 210);

        node.setOpacity(0);
        node.setTranslateY(reduceMotion ? 0 : offsetY);

        FadeTransition fade = new FadeTransition(duration, node);
        fade.setDelay(delay);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.setInterpolator(EASE_OUT_EXPO);

        if (reduceMotion) {
            fade.play();
            return;
        }

        TranslateTransition slide = new TranslateTransition(Duration.millis(230), node);
        slide.setDelay(delay);
        slide.setFromY(offsetY);
        slide.setToY(0);
        slide.setInterpolator(EASE_OUT_EXPO);
        new ParallelTransition(fade, slide).play();
    }

    /** Các phần tử con xuất hiện lần lượt (thẻ thống kê, khối cài đặt...). */
    public static void stagger(List<? extends Node> nodes, AppConfig cfg) {
        stagger(nodes, cfg, 55, 12);
    }

    public static void stagger(List<? extends Node> nodes, AppConfig cfg, double stepMillis, double offsetY) {
        int i = 0;
        for (Node n : nodes) {
            enter(n, cfg, Math.min(i++ * stepMillis, 400), offsetY);
        }
    }

    /** Phóng nhẹ từ 96% lên 100% kèm fade, dùng cho hộp thoại và popup. */
    public static void popIn(Node node, AppConfig cfg) {
        if (node == null) return;
        boolean reduceMotion = reduced(cfg);
        node.setOpacity(0);
        FadeTransition fade = new FadeTransition(Duration.millis(reduceMotion ? 55 : 160), node);
        fade.setToValue(1);
        fade.setInterpolator(EASE_OUT_EXPO);
        if (reduceMotion) {
            fade.play();
            return;
        }
        node.setScaleX(0.96);
        node.setScaleY(0.96);
        ScaleTransition grow = new ScaleTransition(Duration.millis(220), node);
        grow.setToX(1);
        grow.setToY(1);
        grow.setInterpolator(SPRING);
        new ParallelTransition(fade, grow).play();
    }

    // ------------------------------------------------------------------
    // Phản hồi khi có lỗi / số liệu thay đổi
    // ------------------------------------------------------------------

    /** Rung ngang ngắn để báo nhập thiếu hoặc sai. */
    public static void shake(Node node, AppConfig cfg) {
        if (node == null || reduced(cfg)) return;
        Timeline t = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(node.translateXProperty(), 0)),
                new KeyFrame(Duration.millis(60), new KeyValue(node.translateXProperty(), -7)),
                new KeyFrame(Duration.millis(120), new KeyValue(node.translateXProperty(), 6)),
                new KeyFrame(Duration.millis(180), new KeyValue(node.translateXProperty(), -4)),
                new KeyFrame(Duration.millis(240), new KeyValue(node.translateXProperty(), 2)),
                new KeyFrame(Duration.millis(290), new KeyValue(node.translateXProperty(), 0)));
        t.play();
    }

    /** Số trên thẻ thống kê chạy từ 0 đến giá trị cuối. */
    public static void countUp(Label label, int target, AppConfig cfg) {
        countUp(label, target, cfg, v -> String.format("%,d", v));
    }

    public static void countUp(Label label, int target, AppConfig cfg, IntFunction<String> format) {
        if (label == null) return;
        if (reduced(cfg) || target <= 0) {
            label.setText(format.apply(target));
            return;
        }
        Transition t = new Transition() {
            { setCycleDuration(Duration.millis(Math.min(900, 380 + target * 4L))); setInterpolator(EASE_OUT_EXPO); }
            @Override protected void interpolate(double frac) {
                label.setText(format.apply((int) Math.round(target * frac)));
            }
        };
        t.setOnFinished(e -> label.setText(format.apply(target)));
        t.play();
    }

    // ------------------------------------------------------------------
    // Hiệu ứng toàn cục: nhấn nút, ripple, nâng thẻ khi rê chuột
    // ------------------------------------------------------------------

    /**
     * Gắn ripple (vòng tròn mờ lan từ điểm bấm) cho mọi nút bằng event filter.
     * Cố ý KHÔNG phóng/thu nhỏ nút và KHÔNG dịch thẻ khi rê chuột: transform làm chữ bị nhòe,
     * thu nhỏ khung nút khiến con trỏ "rơi ra ngoài" nút lúc đang bấm (nút không nhận click),
     * còn dịch thẻ 2px làm con trỏ chạm mép dưới bị nhấp nháy lên xuống.
     * Tự tắt khi bật "Giảm chuyển động" trong Cài đặt.
     */
    public static void install(Scene scene, AppConfig cfg, Pane rippleLayer) {
        if (rippleLayer == null) return;
        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (reduced(cfg)) return;
            ButtonBase b = buttonAt(e.getTarget());
            if (b == null || b.isDisabled()) return;
            ripple(rippleLayer, b, e);
        });
    }

    private static ButtonBase buttonAt(Object target) {
        Node n = target instanceof Node ? (Node) target : null;
        while (n != null) {
            if (n instanceof ButtonBase) return (ButtonBase) n;
            n = n.getParent();
        }
        return null;
    }

    /** Vòng tròn mờ lan ra từ điểm bấm, bị cắt theo khung (bo góc) của nút. */
    private static void ripple(Pane layer, ButtonBase button, MouseEvent e) {
        Bounds b = layer.sceneToLocal(button.localToScene(button.getBoundsInLocal()));
        if (b == null || b.getWidth() < 1) return;

        boolean onAccent = button.getStyleClass().contains("primary");
        Color color = onAccent ? Color.rgb(255, 255, 255, 0.34) : Color.rgb(184, 90, 43, 0.20);

        double cx = e.getSceneX() - layer.localToScene(0, 0).getX();
        double cy = e.getSceneY() - layer.localToScene(0, 0).getY();
        double maxR = Math.hypot(Math.max(cx - b.getMinX(), b.getMaxX() - cx),
                Math.max(cy - b.getMinY(), b.getMaxY() - cy));

        Circle dot = new Circle(cx, cy, 4, color);
        Group holder = new Group(dot);
        Rectangle clip = new Rectangle(b.getMinX(), b.getMinY(), b.getWidth(), b.getHeight());
        clip.setArcWidth(16);
        clip.setArcHeight(16);
        holder.setClip(clip);
        holder.setMouseTransparent(true);
        layer.getChildren().add(holder);

        Timeline t = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(dot.radiusProperty(), 4),
                        new KeyValue(dot.opacityProperty(), 1)),
                new KeyFrame(Duration.millis(480),
                        new KeyValue(dot.radiusProperty(), maxR, EASE_OUT_EXPO),
                        new KeyValue(dot.opacityProperty(), 0, Interpolator.EASE_IN)));
        t.setOnFinished(ev -> layer.getChildren().remove(holder));
        t.play();
    }

    /** Dùng cho đường "bây giờ" trên lịch: nhấp nháy nhẹ liên tục. */
    public static void pulse(Node node, AppConfig cfg) {
        if (node == null || reduced(cfg)) return;
        FadeTransition t = new FadeTransition(Duration.millis(1400), node);
        t.setFromValue(1);
        t.setToValue(0.45);
        t.setAutoReverse(true);
        t.setCycleCount(Animation.INDEFINITE);
        t.setInterpolator(Interpolator.EASE_BOTH);
        t.play();
    }

    /** Parent helper để các view gọi stagger trên danh sách con. */
    public static void staggerChildren(Parent parent, AppConfig cfg) {
        stagger(parent.getChildrenUnmodifiable(), cfg);
    }
}
