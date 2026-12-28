using System;
using System.Drawing;
using System.Windows.Forms;
using Safeguard.Guard;

namespace Safeguard.Windows
{
    /// <summary>
    /// What stands on the screen over something that was closed: why, when it opens again if
    /// it does by itself, and one button. It takes the keyboard, so nothing typed goes on to
    /// what was behind it.
    /// </summary>
    internal sealed class CoverForm : Form
    {
        private static readonly Color Green = Color.FromArgb(0x1F, 0x3B, 0x33);
        private static readonly Color Paper = Color.FromArgb(0xF4, 0xF2, 0xEC);
        private static readonly Color Soft = Color.FromArgb(0xC9, 0xD6, 0xD0);

        private readonly TableLayoutPanel rows = new TableLayoutPanel();
        private readonly Label name = Line(10f, FontStyle.Bold, Soft);
        private readonly Label reason = Line(15f, FontStyle.Bold, Paper);
        private readonly Label opens = Line(10.5f, FontStyle.Regular, Soft);
        private readonly Label when = Line(26f, FontStyle.Bold, Paper);
        private readonly Button ok = new Button();

        private const int Wide = 520, Edge = 32;

        public CoverForm()
        {
            // Sized by hand for the screen's scaling: the text is in points and grows with it, and the window is to grow as much.
            AutoScaleMode = AutoScaleMode.None;
            FormBorderStyle = FormBorderStyle.None;
            StartPosition = FormStartPosition.Manual;
            ShowInTaskbar = false;
            TopMost = true;
            BackColor = Green;
            KeyPreview = true;
            ClientSize = new Size(Px(Wide), Px(260));
            Text = "Safeguard";

            rows.ColumnCount = 1;
            rows.Dock = DockStyle.Fill;
            rows.Padding = new Padding(Px(Edge));
            rows.BackColor = Green;
            rows.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 100));

            ok.AutoSize = true;
            ok.MinimumSize = new Size(Px(120), Px(40));
            ok.FlatStyle = FlatStyle.Flat;
            ok.FlatAppearance.BorderSize = 0;
            ok.BackColor = Paper;
            ok.ForeColor = Green;
            ok.Font = new Font("Segoe UI", 10.5f, FontStyle.Bold);
            ok.Margin = new Padding(0, Px(20), 0, 0);
            ok.Click += (_, __) => Hide();

            foreach (Control row in new Control[] { name, reason, opens, when, ok })
            {
                rows.RowStyles.Add(new RowStyle(SizeType.AutoSize));
                rows.Controls.Add(row);
            }
            Controls.Add(rows);
            AcceptButton = ok;
            KeyDown += (_, e) => { if (e.KeyCode == Keys.Escape) Hide(); };
        }

        private int Px(int at96) => (int)Math.Round(at96 * DeviceDpi / 96.0);

        private static Label Line(float size, FontStyle style, Color colour) => new Label
        {
            AutoSize = true,
            Font = new Font("Segoe UI", size, style),
            ForeColor = colour,
            BackColor = Color.Transparent,
            Margin = new Padding(0, 0, 0, 8),
            UseMnemonic = false,
        };

        // Asked for by another program's window being closed, so it may come to the front on its own.
        protected override bool ShowWithoutActivation => false;

        /// <summary>Shows <paramref name="cover"/> in the middle of <paramref name="screen"/>.</summary>
        public void Present(Cover cover, Rectangle screen)
        {
            RightToLeft = cover.Rtl ? RightToLeft.Yes : RightToLeft.No;
            RightToLeftLayout = cover.Rtl;
            name.Text = cover.Title;
            reason.Text = cover.Reason;
            opens.Text = cover.Opens ?? "";
            opens.Visible = !string.IsNullOrEmpty(cover.Opens);
            when.Text = cover.When ?? "";
            when.Visible = !string.IsNullOrEmpty(cover.When);
            ok.Text = cover.Ok;

            var inner = ClientSize.Width - rows.Padding.Horizontal;
            foreach (var line in new[] { name, reason, opens, when }) line.MaximumSize = new Size(inner, 0);
            rows.PerformLayout();
            ClientSize = new Size(ClientSize.Width, rows.GetPreferredSize(new Size(ClientSize.Width, 0)).Height);
            Location = new Point(screen.Left + (screen.Width - Width) / 2, screen.Top + (screen.Height - Height) / 2);
            if (!Visible) Show();
            Activate();
            ok.Focus();
        }
    }
}
